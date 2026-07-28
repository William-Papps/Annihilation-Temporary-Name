# Ground-Truth Trace Validation Matrix

The two datasets are code-separated in `GroundTruthCatalog`: `LEGITIMATE` scenarios must not accumulate meaningful evidence, while `SYNTHETIC_CHEAT` scenarios must create experimental evidence. Expected results are defined independently of detector output. Unit-generated fixtures are not presented as native-client captures.

## Legitimate movement

| Group | Required categories | Executable fixture | Sanitized live JSONL | Current safe behavior |
|---|---|---:|---:|---|
| Basic | standing, walking, sprinting, sprint-jumping, repeated jumping, sneaking, edge movement | narrow ordinary full-block fixtures only | no | unsupported/missing cadence is `INCONCLUSIVE` |
| Shapes | stairs, slabs, fences/walls, doors/trapdoors | no | no | partial shape is `INCONCLUSIVE` |
| Friction | ice, packed ice, blue ice, slime, honey, soul sand | no | no | special material is `INCONCLUSIVE` |
| Fluids/constraints | water, lava, swimming, climbing, cobwebs, scaffolding | no | no | unsupported mode is `INCONCLUSIVE` |
| Vertical/server action | falling, fall damage, knockback, explosions, teleports, respawns | partial unit coverage | no | typed active action/transition is `INCONCLUSIVE` or `EXEMPT` |
| Network/lifecycle | chunk borders, world changes, lag spikes, packet bursts, high/variable latency, low TPS | cadence/health unit coverage | no | missing/ambiguous state is `INCONCLUSIVE` |
| Annihilation | Acrobat, Assassin, Dasher, Scout, Scorpio, Swapper, Tank, Wizard, Rift Walker, Transporter, Vampire, Defender, Ninja/Hunter knockback, launch pads | typed API bounds tests | no | exact active typed window is `INCONCLUSIVE` |

Native capture completion: **0 required live sessions captured in this repository**. `/ac calibrate start|stop|report` now produces the required sanitized JSONL schema, but a trusted operator must collect the sessions. Movement therefore remains `EXPERIMENTAL`.

## Synthetic movement

The catalog fixes expectations for sustained speed, low/vertical flight, deterministic no-slow, timer, velocity modification, invalid climbing/fluid movement, impossible step, and ground spoofing. Existing executable fixtures cover ordinary full-block speed divergence, timer cadence, velocity non-response, and full-block ground claims. Flight, climbing, fluids, no-slow, and step-height traces remain unimplemented because the corresponding legitimate physics are not yet deterministic. Timer and standalone invalid-ground are disabled by default pending live validation.

## Combat

Executable tests cover legal historical intersection, clearly excessive reach, a legal candidate among several reconstructions, nearby stale-rotation ray miss, a mixed nearby-miss/distant-intersection set, distant ray miss outside every plausible eye-to-box range, confirmed current block occlusion, and teleport-adjacent uncertainty. Still required: native legal high-latency/sprint/knockback/fast-target traces, historical block-state replay, non-player entities, invalid-entity ordering, and ability-generated damage confirmation in a live match.

## Mining

Executable tests cover early finish, no start, abort continuation, target mismatch, legal Efficiency/Haste-equivalent progress, registered class speed, Creative, instant break, resource regeneration, tool-change ambiguity, high uncertainty, and low TPS. Still required: native tools/effects across representative blocks, observed inventory transaction ordering, overlapping targets from native clients, Nexus/custom protected blocks, and live infinite-mine regeneration.

No dataset has promoted a check. `SHADOW_VALIDATED = none`; `ENFORCEMENT_ELIGIBLE = none`.
