# mcRust Benchmark Datapack - Tick (runs every tick while active)
# Moves player 0.5 blocks along X each tick (fixed path, same as /mcrust fpstest)
# Counts ticks for timing comparison across configurations.

scoreboard players add @s mcrust_bench_ticks 1

# Fixed path: move 0.5 blocks along X each tick
execute at @s run tp @s ~0.5 ~ ~

# Reschedule if still active
execute if score @s mcrust_bench_active matches 1 run schedule function mcrust:bench_tick 1t
