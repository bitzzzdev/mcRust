# mcRust Benchmark Datapack - Tick logic (called by schedule from benchmark_start and bench_tick itself)
scoreboard players add @s mcrust_bench_ticks 1

# Fixed path: move 0.5 blocks along X each tick (same path as /mcrust fpstest)
execute at @s run tp @s ~0.5 ~ ~

# Reschedule if still active
execute if score @s mcrust_bench_active matches 1 run schedule function mcrust:bench_tick 1t
