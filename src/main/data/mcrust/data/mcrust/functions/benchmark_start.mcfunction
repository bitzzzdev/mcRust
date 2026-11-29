# mcRust Benchmark Datapack - Start
# Run: /function mcrust:benchmark_start
# Prerequisites: Stand where you want the benchmark to begin. Cheats must be enabled.

scoreboard objectives add mcrust_bench_active dummy "Benchmark Active"
scoreboard objectives add mcrust_bench_ticks dummy "Benchmark Ticks"

scoreboard players set @s mcrust_bench_active 1
scoreboard players set @s mcrust_bench_ticks 0

schedule function mcrust:bench_tick 1t

tellraw @s [{"text":"mcRust: Benchmark started. ","color":"gold"},{"text":"Fixed path: +0.5 blocks/X per tick. Use /function mcrust:benchmark_stop to end.","color":"gray"}]
