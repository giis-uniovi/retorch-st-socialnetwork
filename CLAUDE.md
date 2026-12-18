# CLAUDE.md — retorch-st-socialnetwork

This repository is a **demonstrator of the [RETORCH framework](https://github.com/giis-uniovi/retorch)**
(resource-aware E2E test orchestration). It contains three cooperating layers:

1. **A Java E2E test suite** (`src/test`) — Selenium UI tests + HTTP API tests against the social network.
2. **The System Under Test (SUT)** (`sut/`) — a fork of DeathStarBench Social Network: C++ (C++23)
   Thrift microservices behind an OpenResty gateway. **See [`sut/CLAUDE.md`](sut/CLAUDE.md)** for the SUT's
   architecture, endpoint catalog, and known quirks — do not duplicate that knowledge here.
3. **RETORCH orchestration** (`.retorch/`, `Jenkinsfile`, `orchestrate.ps1`) — generates and runs the CI
   pipeline that schedules tests into parallel TJobs based on the resources each test declares.

---

## Iron rules for the agent

These rules always apply; the agent must follow them in every task.

### 1. Think Before Coding

**Don't assume. Don't hide confusion. Surface tradeoffs.**

Before implementing:
- State your assumptions explicitly. If uncertain, ask.
- If multiple interpretations exist, present them - don't pick silently.
- If a simpler approach exists, say so. Push back when warranted.
- If something is unclear, stop. Name what's confusing. Ask.

### 2. Simplicity First

**Minimum code that solves the problem. Nothing speculative.**

- No features beyond what was asked.
- No abstractions for single-use code.
- No "flexibility" or "configurability" that wasn't requested.
- No error handling for impossible scenarios.
- If you write 200 lines and it could be 50, rewrite it.

Ask yourself: "Would a senior engineer say this is overcomplicated?" If yes, simplify.

### 3. Surgical Changes

**Touch only what you must. Clean up only your own mess.**

When editing existing code:
- Don't "improve" adjacent code, comments, or formatting.
- Don't refactor things that aren't broken.
- Match existing style, even if you'd do it differently.
- If you notice unrelated dead code, mention it - don't delete it.

When your changes create orphans:
- Remove imports/variables/functions that YOUR changes made unused.
- Don't remove pre-existing dead code unless asked.

The test: Every changed line should trace directly to the user's request.

### 4. Goal-Driven Execution

**Define success criteria. Loop until verified.**

Transform tasks into verifiable goals:
- "Add validation" → "Write tests for invalid inputs, then make them pass"
- "Fix the bug" → "Write a test that reproduces it, then make it pass"
- "Refactor X" → "Ensure tests pass before and after"

For multi-step tasks, state a brief plan:
```
1. [Step] → verify: [check]
2. [Step] → verify: [check]
3. [Step] → verify: [check]
```

Strong success criteria let you loop independently. Weak criteria ("make it work") require constant clarification.

---

## 🚨 IRON RULE — SUT changes require a full rebuild + redeploy + test run

**If you change ANYTHING under `sut/` (C++ sources, headers, CMakeLists, Dockerfiles, nginx/Lua scripts,
HTML/JS pages, configs, thrift definitions, scripts...), the task is NOT done until you have:**

1. **Rebuilt the SUT Docker images** — `docker compose -p <project> build` (the microservices image compiles
   all C++ services from source; a code change that is never compiled is unverified).
2. **Redeployed the stack** — `docker compose -p <project> up -d` (or `./deploy-local.ps1|sh`) and confirmed
   `http://localhost:8080` serves the "Death Star" page.
3. **Run the full E2E test suite** — `mvn test` — and confirmed it is **green**.

No exceptions. A change that "only touches a comment", "only touches HTML", or "compiles locally" still goes
through all three steps. Static pages and Lua scripts are baked into/mounted by the gateway image; C++ is
compiled inside the image; nothing under `sut/` is hot-reloaded reliably.

---

## Repository layout

| Path | What it is |
|------|------------|
| `src/test/java/giis/socialnetwork/e2e/functional/` | The E2E suite: `tests/` (Selenium UI), `tests/api/` (HTTP API), `pages/` (page objects), `common/` (base classes), `utils/` (waits/clicks) |
| `src/test/resources/test.properties` | `BROWSER_USER=CHROME`, `LOCALHOST_URL=http://localhost:8080` (fallback SUT URL) |
| `sut/` | The SUT (DeathStarBench fork). **Read [`sut/CLAUDE.md`](sut/CLAUDE.md)** |
| `docker-compose.yml` | Whole SUT stack: 28 services, external network `jenkins_network`, container names prefixed `${TJOB_NAME}-`, only `nginx-thrift` publishes a host port (`${frontend_port}:8080`) |
| `deploy-local.ps1` / `deploy-local.sh` | Simple local deploy: project `default`, port 8080, waits for "Death Star", `-Down`/`--down` tears down |
| `redeploy-local.ps1` / `redeploy-local.sh` | Env-file-driven redeploy: loads `.retorch/envfiles/local.env`, project `local`, `-NoBuild`/`--no-build` skips image build |
| `.retorch/envfiles/` | `local.env` + per-TJob env files `tjoba.env`…`tjobl.env` (each sets `TJOB_NAME`/`frontend_port` so parallel stacks don't collide) |
| `.retorch/configurations/` | `SocialNetworkSystemResources.json` (the RETORCH resource model: `web-browser`, `frontend`, `user`, `post`, `social-graph`, `home-timeline`, `user-timeline`) and `retorchCI.properties` |
| `.retorch/scripts/` | CI lifecycle scripts (`coilifecycles/`, `tjoblifecycles/`, log/wait helpers) invoked by the Jenkinsfile |
| `Jenkinsfile` | **Generated by RETORCH** (`orchestrate.ps1`) — 12 parallel TJobs (tjoba–tjobl) in 3 sequential stages, each with its own compose stack |
| `orchestrate.ps1` + `retorch-orchestration-*-standalone.jar` | Regenerates the Jenkinsfile from the `@AccessMode` annotations + resource model |
| `sonar-project.properties` | SonarCloud config (`my:retorch-st-socialnetwork`) — **scans `sut/` (sources) and `src/test` (tests)**, with `third_party/gen-*/wrk2/...` excluded |
| `pom.xml` | `io.github.giis-uniovi:retorch-st-socialnetwork` — see build details below |

---

## Building & running the test suite

```bash
mvn test                       # full suite against http://localhost:8080 (SUT must be deployed)
mvn test -Dtest=TestApiUsers   # a single class
```

- **Java 8** (`maven.compiler.source/target=1.8`) — test code must be Java-8 compatible (no records, no `var`).
- **JUnit Jupiter 6** (Jupiter-style `@Test`/`Assertions`), **Selenium 4**, **Selema**
  (`io.github.javiertuya:selema` — owns the WebDriver lifecycle and screenshots/video on failure; do not add a
  custom driver manager or TestWatcher), **Gson**, **Apache HttpClient 4.x**, **SLF4J/log4j2**.
- Surefire: `testFailureIgnore=true` (build stays SUCCESS on test failures — always read the
  `Tests run: X, Failures: Y, Errors: Z` totals, not the build result), build dir is `target/${TJOB_NAME}`.
- **Config resolution** (both base classes): `SUT_URL` system property → `SUT_URL` env var →
  `LOCALHOST_URL` from `test.properties`.
- `SELENOID_PRESENT` env var switches Selenium from local Chrome to a remote hub
  (`http://selenium-hub:4444/wd/hub`) with video + failure watermark.
- Maven profiles: `local-execution` auto-activates when `-DTJOB_NAME` is absent (sets `TJOB_NAME=local`);
  `publish-github` / `publish-maven` are release-only.
- CI invocation shape: `mvn test -Dtest="<Class#method>,..." -DTJOB_NAME=<tjob> -DSUT_URL=<url>`.

## Deploying the SUT locally

```powershell
.\deploy-local.ps1            # build + up + wait (project "default", port 8080)
.\deploy-local.ps1 -Down      # tear down
```

The compose stack builds **one** C++ image (`sut/Dockerfile`, two-stage: ubuntu:26.04 + GCC 14 / C++23
builder → slim non-root runtime) shared by all app services — each compose service selects its binary via
`entrypoint:`. The gateway (`nginx-thrift`) is built from `sut/docker/openresty-thrift/xenial/Dockerfile`.
Requires Docker Desktop running and the external network `jenkins_network` (the scripts create it).

---

## RETORCH orchestration & CI — rules for editing tests

- **Every test method carries `@AccessMode(...)` annotations** (`giis.retorch.annotations`) declaring which
  logical resources it uses (`user`, `post`, `social-graph`, `home-timeline`, `user-timeline`, `frontend`,
  `web-browser`) and how (`READONLY`/`READWRITE`, concurrency, sharing). **These are load-bearing**: the
  Jenkinsfile's TJob schedule is generated from them.
  - **Never drop or alter existing `@AccessMode` annotations during refactors.**
  - **Never rename existing test classes or methods** — the Jenkinsfile references them as `Class#method`.
  - New test methods must declare a sensible `@AccessMode` set (copy the pattern of sibling tests) and are
    only picked up by CI after regenerating the Jenkinsfile with `orchestrate.ps1`.
- CI runs on Jenkins (agent label `xretorch-agent`); GitHub Actions only triggers the SonarCloud scan.
- Each CI TJob deploys its **own** full compose stack (`--env-file .retorch/envfiles/<tjob>.env -p <tjob>`),
  runs its assigned test subset, and tears down.

## Test-suite conventions

- Unique test users are derived from `System.currentTimeMillis()`; API fixtures go through
  `BaseApiClass.createUserWithName(label)`, UI fixtures through the `BaseLoggedClass` user helpers.
- The SUT is **eventually consistent** on the home-timeline (async fan-out): API tests poll
  (`TestApiTimeline`), UI tests retry-refresh (`Waiter.waitForPostText`). Don't replace polling with sleeps.
- Respect the documented SUT quirks (see `sut/CLAUDE.md` → "Known bugs & quirks"): arrange **≥1 follower
  before composing** (empty-`ZADD` 500), tolerate `{}` instead of `[]` for an empty home-timeline, and don't
  re-navigate right after follow/unfollow form submits (redirect race).
- Selenium UI tests have a rare Chrome flake on the signup navigation; on a single unexpected UI failure,
  re-run that class before suspecting a regression.
