# Prompt reading speed by threads and batch, POCO X7 Pro, 2026-12-11

llama-bench (KleidiAI, no OpenMP build in /data/local/tmp/companion-bench), gemma-4-E4B-abliterated-qat-Q4_0, pp256, fa on, 2 runs each. Phone 34 °C at the start, 40 °C at the end of the second table.

| model                          |       size |     params | backend    | threads | n_ubatch |  fa |            test |                  t/s |
| ------------------------------ | ---------: | ---------: | ---------- | ------: | -------: | --: | --------------: | -------------------: |
| gemma4 E4B Q4_0                |   4.79 GiB |     7.46 B | CPU        |       4 |       32 |   1 |           pp256 |         35.51 ± 0.49 |
| gemma4 E4B Q4_0                |   4.79 GiB |     7.46 B | CPU        |       6 |       32 |   1 |           pp256 |         38.19 ± 0.06 |
| gemma4 E4B Q4_0                |   4.79 GiB |     7.46 B | CPU        |       8 |       32 |   1 |           pp256 |         42.23 ± 1.31 |
| gemma4 E4B Q4_0                |   4.79 GiB |     7.46 B | CPU        |       4 |       64 |   1 |           pp256 |         17.57 ± 0.08 |
| gemma4 E4B Q4_0                |   4.79 GiB |     7.46 B | CPU        |       6 |       64 |   1 |           pp256 |         11.36 ± 0.58 |
| gemma4 E4B Q4_0                |   4.79 GiB |     7.46 B | CPU        |       8 |       64 |   1 |           pp256 |         13.97 ± 0.02 |

| model                          |       size |     params | backend    | threads | n_ubatch |  fa |            test |                  t/s |
| ------------------------------ | ---------: | ---------: | ---------- | ------: | -------: | --: | --------------: | -------------------: |
| gemma4 E4B Q4_0                |   4.79 GiB |     7.46 B | CPU        |       8 |        8 |   1 |           pp256 |         40.71 ± 1.06 |
| gemma4 E4B Q4_0                |   4.79 GiB |     7.46 B | CPU        |       8 |       16 |   1 |           pp256 |         37.22 ± 0.15 |
| gemma4 E4B Q4_0                |   4.79 GiB |     7.46 B | CPU        |       8 |       24 |   1 |           pp256 |         37.70 ± 0.72 |
| gemma4 E4B Q4_0                |   4.79 GiB |     7.46 B | CPU        |       8 |       32 |   1 |           pp256 |         38.79 ± 0.46 |

Chosen: 8 threads for reading the prompt, 4 for writing (earlier test), batch 32.
