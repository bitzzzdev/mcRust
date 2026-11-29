# mcRust Benchmark Datapack - Tick (runs every tick while active)
# Moves player 0.5 blocks along X each tick (fixed path, same as /mcrust fpstest)
# Counts ticks for timing comparison across configurations.

execute if score @s mcrust_bench_active matches 1 run function mcrust:bench_tick
