# mcRust Benchmark Datapack - Stop
# Run: /function mcrust:benchmark_stop

scoreboard players set @s mcrust_bench_active 0

tellraw @s [{"text":"mcRust: Benchmark stopped. ","color":"gold"},{"score":{"name":"@s","objective":"mcrust_bench_ticks"},"color":"white"},{"text":" ticks elapsed. Compare FPS across vanilla, modded, and Vulkan configurations using the same world seed and starting area.","color":"gray"}]
