# Changelog

## [Unreleased]

### P0 — 2026-12-18
- Spec basis recorded: **v1.0 + v1.1 overrides** (v1.1 wins on conflicts).
- Added folder tree per spec, doc stubs, `docs/SPEC_v1.1.md`, `ROADMAP.md`, `TASKS.md`.
- Version proposal approved. AGP changed to 9.3.1 because official Kotlin 2.4.21 compatibility ends at AGP 9.3.1; other approved versions are unchanged.
- Added ADRs for build versions, replaceable module boundaries/runtime, and proposed retention/encryption policy.
- Added Gradle Kotlin DSL/version catalog, empty Compose + Navigation app, lint and JUnit infrastructure, and GitHub Actions workflow.
- Added Android package tree using temporary `com.example.iranplatereader`.
- P0 step 0.4 resolved Compose 1.13.1's minimum compile API 37.1 with AGP's API 37 minor-1 compile setting; targetSdk and approved tool/dependency versions remain unchanged. Debug APK build and lint pass; unit-test task passes with NO-SOURCE. See `TEST_REPORT.md`.
