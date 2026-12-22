# GVGAI search agents

Four search agents that play a puzzle game in the [GVGAI](https://github.com/GAIGResearch/GVGAI) framework: depth-first search, A*, RTA* and LRTA*(k). All four plan on the same model of the game, so they can be compared level by level.

## What it does

In the game, a vampire has to pick up a key and reach the exit door on a grid with walls and water. Catapults launch it as a bat that flies in a fixed direction until it hits a wall, which is the only way to cross water. Each launch costs a coin, catapults chained in mid-flight are free, and landing over water kills the vampire.

- **Offline agents** (depth-first search and A*) compute the whole plan before the first move and then follow it.
- **Real-time agents** (RTA* and LRTA*(k)) choose one move per tick by looking only at the neighboring states, and learn better heuristic values as they move.

## Demo

![A* solving level 6](docs/astar_level6.gif)

A* solving level 6, slowed down: it picks up coins, uses the catapults to fly over the water, takes the key and reaches the exit in 78 actions.

## How it works

- **Game model (`Estado`).** A state holds the position, whether the agent is flying and in which direction, the coins and key it carries, and the coins, keys and catapults still on the map. `simularMovimiento` applies one action following the game rules, and `equals`/`hashCode` cover the whole state.
- **Depth-first search (`AgenteProfundidad`).** Recursive search with a closed set; it returns the first plan it finds.
- **A\* (`AgenteAStar`).** f = g + h, with a cost of 1 per action and the Manhattan distance to the exit as h. Ties are broken by lower h and then by insertion order, and a closed state is reopened if it is reached again with a lower cost.
- **RTA\* (`AgenteRTAStar`).** Each tick it moves to the neighbor with the lowest f and raises the h of the state it leaves to the second-best f, so it does not keep going back to the same dead end.
- **LRTA\*(k) (`AgenteLRTAStarK`).** Each tick it raises h for the current state to the value of its best neighbor plus one, and propagates the change to up to k = 5 states before moving.

## Design decisions

- **Modeling the game's real timing.** GVGAI needs an extra idle tick to turn the vampire into a bat, and another one when the bat flies over a second catapult. The model includes that tick (`enTransformacion`), and while transforming or flying the only legal action is `ACTION_NIL`. Without it, the simulated plan and the real game fall out of step and the agent dies halfway through the plan.
- **An own grid model instead of GVGAI's forward model.** States are cheap to copy, compare and hash, which is what the closed sets of the offline agents and the h tables of the real-time agents need.
- **Everything that can change belongs in the state.** Coins, keys and catapults disappear once used, so the remaining ones are part of the state. Level 8 shows why: if the state does not record whether the key has been picked up, depth-first search returns a 4-move plan straight to the locked door instead of the 8-move plan that fetches the key first.

## Results

Metrics printed by the agents on three levels of increasing size. The time is the total planning time on the original machine; the other columns are deterministic and are reproduced exactly by `run.sh`.

| Level | Agent | Solved? | Actions | Nodes expanded | Time (ms) |
|---|---|---|---|---|---|
| 0 (16×16) | Depth-first search | Yes | 66 | 157 | 1 |
| | A* | Yes | **48** | 210 | 3 |
| | RTA* | No (dies) | 38 | 38 | 11 |
| | LRTA*(k) | No (dies) | 38 | 38 | 11 |
| 5 (40×40) | Depth-first search | Yes | 217 | 272 | 3 |
| | A* | Yes | **188** | 2,622 | 25 |
| | RTA* | Yes | 1,941 | 1,941 | 618 |
| | LRTA*(k) | Yes | 3,203 | 3,203 | 1,067 |
| 6 (25×25) | Depth-first search | Yes | 139 | 166 | 2 |
| | A* | Yes | **78** | 1,981 | 27 |
| | RTA* | Yes | 403 | 403 | 90 |
| | LRTA*(k) | Yes | 343 | 343 | 92 |

The real-time agents expand one node per tick. LRTA*(k) updated its heuristic table 15, 3,395 and 363 times on levels 0, 5 and 6.

- **A\* finds the shortest plan on every level,** at the cost of expanding the most nodes among the offline agents (up to 2,622). Depth-first search expands far fewer nodes, but its plans are 15–78% longer.
- **The real-time agents learn by walking,** so they need many more moves than A* (1,941 and 3,203 on level 5, against 188). LRTA*(k) needs more moves than RTA* on level 5 but fewer on level 6.
- **Both real-time agents die on level 0.** Looking only one step ahead, they take a catapult that launches them south over water. When the bat hits the wall it is still over water, so there is no legal move left. The offline agents never commit to that flight, because they simulate it to the end before choosing.

## How to run it

Requires Git, Bash and a Java JDK (tested with Java 21). On Windows, use Git Bash or WSL.

```bash
git clone https://github.com/roberto20961/gvgai-search-agents.git
cd gvgai-search-agents
./setup.sh                  # Downloads GVGAI at a fixed commit and compiles everything
./run.sh astar 6 --visual   # Watch A* solve level 6
./run.sh rtastar 0          # Without a window: prints the metrics and the result
```

Agents: `dfs`, `astar`, `rtastar` and `lrtastar`. Levels: 0 to 8.

`setup.sh` makes one change to GVGAI: it raises the tick limit from 2,000 to 5,000, because LRTA*(k) needs more than 3,200 ticks on level 5.

## Project structure

```
gvgai-search-agents/
├── src/
│   ├── agents/
│   │   ├── Estado.java              # Model of the game: state and transitions
│   │   ├── Nodo.java                # Search node: parent, action, g and h
│   │   ├── AgenteProfundidad.java   # Depth-first search
│   │   ├── AgenteAStar.java         # A*
│   │   ├── AgenteRTAStar.java       # RTA*
│   │   └── AgenteLRTAStarK.java     # LRTA*(k)
│   ├── tracks/singlePlayer/
│   │   └── MetricsProvider.java     # Collects and prints the metrics
│   └── Runner.java                  # Plays one level with one agent
├── docs/
│   └── astar_level6.gif             # Demo above
├── game/                            # Game description and levels 0-8
├── setup.sh
└── run.sh
```

## Limitations

- The heuristic is the Manhattan distance to the exit and ignores the key, so while the key is missing it can point the wrong way. The distance to the exit through the nearest key would be more informed and still admissible.
- The real-time agents choose each move from the neighboring states only, so they cannot see traps such as a flight that ends over water.
- The agents assume the game is deterministic and fully observable, which holds for this game.
- Code comments and identifiers are in Spanish.

The game, its levels 0 to 7 and `MetricsProvider` come from the Intelligent Systems Techniques course at the University of Granada; level 8 was designed for this project. GVGAI is licensed under GPL-3.0 and is downloaded by `setup.sh`, not included in this repository.
