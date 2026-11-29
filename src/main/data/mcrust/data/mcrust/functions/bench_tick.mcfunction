# mcRust Benchmark Datapack - Tick logic (called by benchmark_tick)
scoreboard players add @s mcrust_bench_ticks 1

# Fixed path: move 0.5 blocks along X each tick (same path as /mcrust fpstest)
execute at @s run tp @s ~0.5 ~ ~
