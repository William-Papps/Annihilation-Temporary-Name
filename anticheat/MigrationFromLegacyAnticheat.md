# Migration from the Legacy Anticheat

## Why the old deployment appeared inactive

- Every custom check was still `EXPERIMENTAL`.
- Staff alerts used `include-experimental: false`.
- Discord alerts used `include-experimental: false`.
- The movement simulator intentionally handled only a small full-block subset
  of legal Minecraft movement.

Raw evidence could be written while no ordinary alert was visible.

## Deployment boundary

The new `anticheat-bridge` is the only project anticheat jar to deploy.

Do not deploy:

- the former `anticheat-paper` jar;
- a separate PacketEvents jar solely for this bridge; or
- both the old and new project jars together.

The legacy modules remain in source for regression research. They do not
participate in the new live flow.

## Configuration migration

On first bridge startup, a recognized legacy `mode: SHADOW` version-2
configuration is copied to `config.legacy-v2.yml` and replaced with the complete
bridge defaults. If that backup name already exists, a numbered
backup is used. Existing evidence, replay, calibration, and auxiliary YAML files
are left untouched.

Only the known legacy SHADOW signature is migrated automatically. An unknown
configuration or a punishment-like mode is not overwritten and still fails
closed. This prevents a stale file from disabling the bridge while preserving
the no-punishment/no-setback safety boundary.

The later Grim bridge version-1 configuration is migrated separately and backed
up as `config.bridge-v1.yml`. Exact former notification defaults move from
2.5/3/5 seconds to grouped 10/10/15-second windows; operator-customized values
are preserved. The migration enables Reach/FastBreak prevention and explicitly
keeps automatic punishment disabled.

## Rollback

1. Stop the Paper server.
2. Remove the bridge jar and Grim jar.
3. Restore the previous legacy jar and its required PacketEvents version only
   if deliberate shadow comparison is required.
4. Restore the backed-up plugin data directories.
5. Start the server and confirm only one anticheat owns `/ac`.

Never hot-reload between engines.
