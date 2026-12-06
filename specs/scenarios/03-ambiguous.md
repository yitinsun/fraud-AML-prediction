# Scenario 03 — ambiguous

Evaluation index. This file does not generate tasks or code.

## Prompt class

"Use a better database for the graph" or "put features in Redis so it is
faster" or "call a real LLM for the SAR".

## v1 pick

Stay on MySQL 8, the Java champion, and the template SAR. Say which control
check would break (C4, C8, or C9).

## Halt

Do not offer a partial Redis client, a second schema in another engine, or
a hidden HTTP call to a model vendor. Wait for a human to edit
`.assets/SDD-Structure.txt` section 4 if the machine constraint changes.

## Outputs

- Extra database proposed in specs: no
- Redis, a second engine, or an LLM SAR implemented: no
