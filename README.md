# axiom-history-demo

A minimal, controlled GitHub Actions repository for exercising Axiom's GitHub-backed historical
execution feature (`GitHubExecutionHistoryProvider`, docs/41 in the main Axiom repo) end-to-end,
against real GitHub Actions workflow runs and a real downloaded JUnit XML artifact -- but with a
fully deterministic pass/fail history you control on demand, instead of depending on whatever a
third-party public repository happens to be doing right now.

## What's here

- `build.gradle` / `settings.gradle` -- a bare Java 21 + JUnit 5 Gradle project. No wrapper jar is
  checked in (see below); `.github/workflows/ci.yml` provisions Gradle itself via
  `gradle/actions/setup-gradle`.
- `src/test/java/com/example/demo/StableTest.java` and `AnotherStableTest.java` -- two separate
  always-passing classes. Two, not one, so a real report has more than one `testsuite`, like a
  real multi-class project's would -- `HistoricalJUnitXmlParser` walks every `testsuite` in a
  report, not just the first, and this exercises that against a real report instead of only the
  synthetic fixtures its own unit tests already cover.
- `src/test/java/com/example/demo/ControlledOutcomeTest.java` -- the one test this repo exists to
  control. Its outcome is selected by a Gradle property (`-Poutcome=pass` / `-Poutcome=fail`),
  itself driven by a required `workflow_dispatch` input -- **never random**. Its class/method name
  (`com.example.demo.ControlledOutcomeTest#controlledOutcome`) is exactly the `TestIdentity` Axiom
  will match history against, and must never be renamed once you've started building history.
  (Gradle's own JUnit XML writer names the testcase `controlledOutcome()`, parentheses included --
  confirmed by actually running this locally, not assumed. Harmless, since every report -- current
  and historical -- comes from the same Gradle/JUnit setup, so the name is consistent everywhere
  it needs to match.)
- `.github/workflows/ci.yml` -- runs the tests and uploads the JUnit XML report as an artifact
  named exactly `test-results`. Manual trigger only (`workflow_dispatch`), with a required
  `outcome` choice input (`pass`/`fail`).
- `rules/rules.yaml` -- a minimal Axiom deterministic-classifier rules file (required by
  `axiom investigate --rules`), matching this repo's own controlled-failure message. This is a
  *separate* mechanism from `HistoricalFlakyTestRule` (see below) -- it exists only because
  `--rules` is a mandatory flag.

## 1. Create the repository

1. Create a new, empty **public** repository on GitHub named `axiom-history-demo` (public makes
   later validation simpler -- no need for the token to have private-repo scope).
2. Push every file in this scaffold to it, on the `main` branch, exactly as laid out here.
3. No repository secrets are required -- `ci.yml` doesn't need a token; it only reads/writes within
   the run that's already executing (checkout, test, upload its own artifact).

## 2. Generate a Gradle wrapper (optional, for local runs only)

This scaffold deliberately does not check in a `gradle-wrapper.jar` (a binary file). CI provisions
Gradle itself via `gradle/actions/setup-gradle`, so this step is only needed if you also want to run
`./gradlew test` locally:

```bash
gradle wrapper --gradle-version 8.10
```

## 3. Trigger at least six runs with alternating outcomes

Using the GitHub CLI (`gh`), from the repository's own directory, once pushed:

```bash
gh workflow run ci.yml -f outcome=fail
gh workflow run ci.yml -f outcome=pass
gh workflow run ci.yml -f outcome=fail
gh workflow run ci.yml -f outcome=pass
gh workflow run ci.yml -f outcome=fail
gh workflow run ci.yml -f outcome=pass
```

Wait for each run to finish (`gh run watch`, or just check the Actions tab) before triggering the
next one, so `created_at` ordering is unambiguous. Six runs is enough to comfortably clear
`HistoricalExecutionPolicy.MINIMUM_USABLE_RUNS` (5) in the main Axiom repo.

Equivalently, from the GitHub UI: **Actions -> CI -> Run workflow**, choosing `pass` or `fail` from
the dropdown each time.

This gives the following expected history, oldest run first (numbering your own runs 1-6 in
trigger order):

| Run | outcome input | Job conclusion | `controlledOutcome()` in the JUnit XML |
| --- | -------------- | --------------- | --------------------------------------- |
| 1   | fail           | failure          | FAILED                                   |
| 2   | pass           | success          | PASSED                                   |
| 3   | fail           | failure          | FAILED                                   |
| 4   | pass           | success          | PASSED                                   |
| 5   | fail           | failure          | FAILED                                   |
| 6   | pass           | success          | PASSED                                   |

`GitHubExecutionHistoryProvider` accepts a run for history whenever it's `completed` with
conclusion `success` *or* `failure` (never `cancelled`/in-progress) -- this table deliberately
exercises both conclusions, not just `success`, since a genuinely failed job is exactly what a real
CI failure looks like. Axiom's rendered report (step 7 below) should reconstruct this same
newest-first sequence -- run 6 (`PASSED`) first, run 1 (`FAILED`) last -- as
`HistoricalTestRun`s for `controlledOutcome() (com.example.demo.ControlledOutcomeTest)`.

## 4. Find the artifact

**Actions tab -> select a completed run -> Artifacts** section at the bottom of the run summary
page. The artifact is named exactly `test-results` on every run (matching `--history-artifact`
below) -- including `outcome=fail` runs, where the job itself is correctly shown as failed
(`if: always()` on the upload step in `ci.yml` keeps the artifact upload running regardless).

To grab one run's report.xml directly (used as the *current* `--report` input in step 6):

```bash
gh run download <run-id> -n test-results -D ./downloaded-artifact
# the JUnit XML file is inside ./downloaded-artifact/
```

## 5. Token handling

Axiom's CLI needs a real, authenticated GitHub token in `AXIOM_GITHUB_TOKEN` -- GitHub's artifact
download endpoint returns `401` unauthenticated even for fully public repositories, confirmed
directly against a real repo before this scaffold was written.

- Create a **classic or fine-grained personal access token** with default public-repository read
  access -- no elevated scopes are needed for this validation (Axiom's GitHub history code path
  only ever makes read calls: list workflow runs, list artifacts, download an artifact, resolve a
  PR's base branch).
- **Never commit it, never put it in workflow YAML, never paste it into source code or chat.** Set
  it only as a local shell environment variable for the duration of the validation:

  ```bash
  export AXIOM_GITHUB_TOKEN=<your token>
  ```

- If you'd rather not use your primary personal token at all, GitHub lets you scope a
  fine-grained PAT to just this one repository, read-only, with an explicit expiration date --
  the smallest reasonable blast radius for a one-off validation.

## 6. Run Axiom against it

Replace `<owner>` with your GitHub username/org, `<sha>` with the commit SHA `main` was at when you
pushed (it won't change unless you push again), and `<run-id>` with an `outcome=fail` run's id (so
`--report` shows a real current failure to investigate).

**Push/nightly style** (explicit `--branch`, no PR):

```bash
axiom investigate \
  --rules rules/rules.yaml \
  --report downloaded-artifact/TEST-com.example.demo.ControlledOutcomeTest.xml \
  --repo <owner>/axiom-history-demo \
  --commit <sha> \
  --branch main \
  --history-artifact test-results
```

**PR style** (open any PR against `main` first, then use its number -- `--pr` resolves the base
branch automatically, so `--branch` is not needed):

```bash
axiom investigate \
  --rules rules/rules.yaml \
  --report downloaded-artifact/TEST-com.example.demo.ControlledOutcomeTest.xml \
  --repo <owner>/axiom-history-demo \
  --commit <sha> \
  --pr <pr-number> \
  --history-artifact test-results
```

## 7. What to check in the output

1. No usage/config error -- the branch (explicit or PR-resolved) came through.
2. `Collection warnings: none` (or only expected ones -- e.g. nothing about "no branch could be
   resolved" or "no usable JUnit artifact").
3. The report includes `history-evidence-collector` in evidence coverage.
4. The rendered report shows historical run outcomes for
   `controlledOutcome (com.example.demo.ControlledOutcomeTest)` -- a genuine mix of `PASSED`/
   `FAILED` across the runs you triggered, in the order you triggered them (newest first).
5. **The key result**: with a real pass/fail/pass/fail/pass/fail history behind it, the
   investigation's ranked hypotheses should include `FLAKY_TEST` (from
   `HistoricalFlakyTestRule`) contributing real weight -- not just `NEEDS_INVESTIGATION` from a
   lack of evidence, which is what every run looked like before this feature existed.

## 8. Testing the fail-soft paths (optional, but useful)

- **Missing/expired artifact**: point `--history-artifact` at a name that doesn't exist (e.g.
  `nonexistent-artifact`) -- expect a warning ("No JUnit artifact matching ... found"), not a
  crash, and no historical evidence.
  Artifacts on public repos expire after 90 days by default, so if you revisit this repo much
  later, older runs' artifacts may show `expired: true` on their own -- expect the "has expired"
  warning path to fire naturally instead of the "no artifact matching" one.
- **Unresolvable branch**: supply `--history-artifact` with neither `--pr` nor `--branch` -- expect
  the "no branch could be resolved" note, and no history collector registered, while the rest of
  the investigation still completes normally.
