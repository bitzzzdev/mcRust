# mcRust FPS Benchmark - Single command test
# Run: /function mcrust:fps_test
# Moves player 50 blocks along X and reports elapsed game ticks.

scoreboard objectives add mcrust_fps_start dummy
scoreboard objectives add mcrust_fps_end dummy
scoreboard objectives add mcrust_fps_ticks dummy

scoreboard players set @s mcrust_fps_ticks 0
execute store result score @s mcrust_fps_start run time query
schedule function mcrust:fps_test_move 1t
