# Changelog — 6.1.0

**Released:** 2026-10-25

Builds MCAgents against the Minecraft 26.3 server APIs and moves publishing onto
the shared MCEngine release workflows, which now run only when a
`release/{version}` pull request merges. No command, configuration key, or
provider API changed; server owners replace the jar, and extension authors have
nothing to do.

## Changed

- Every Bukkit-facing module compiles against the 26.3 server API line:
  `spigot-api` `26.3-R0.1-SNAPSHOT` in `bukkit`, `platforms/spigotmc` and
  `platforms/engine`, `paper-api` `26.3.build.+` in `platforms/papermc`, and
  `folia-api` `26.3.build.5-alpha` in `platforms/foliamc` (Folia has no stable
  26.3 build yet, so the newest alpha is used) (#39).
- `bukkit` declares `org.jetbrains:annotations` `compileOnly`, because
  `spigot-api` 26.3 no longer puts the annotations on the compile classpath (#39).
- `.github/workflows/publish.yml` and `.github/workflows/release.yml` keep their
  triggers and permissions here and delegate the steps to the shared
  `MCEngine/actions` workflows, so the release logic lives in one place. Release
  attaches the universal `MCAgents-{version}.jar` built from `platforms/engine`,
  with this file as the release notes (#37).
- Publish runs only when a pull request from a `release/{version}` branch merges
  into `master`, instead of on every push to `master`; `workflow_dispatch` stays
  as a retry. Release follows Publish runs on `release/**` and `master`.

## Fixed

- The Release workflow grants `packages: read`, which the shared release build
  needs to resolve plugin libraries from GitHub Packages (#38).
