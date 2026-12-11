# Prompt reading: 4 vs 8 threads on a warm phone (2026-12-11)

POCO X7 Pro, gemma-4-E4B-abliterated-qat-Q4_0, llama-bench (KleidiAI, no OpenMP), `-p 128 -n 0 -fa 1 -ub 32 -b 32 -r 1`.
Battery 39.4 C, charging; little cores at 1.2 GHz, big at 1.8-2.0 GHz (max 3.25).

| threads | pp128 tok/s |
|---|---|
| 4 | 18.57 |
| 8 | 9.50 |

The cool-phone result the app was set from (`llm-threads-batch-20261211.md`): 8 threads 42, 4 threads 36.
In the app with 8 threads the instructions read at about 3-4 tok/s while warm. The app now always reads with 4.
