import java.util.LinkedHashMap;
import java.util.Map;

import tracks.ArcadeMachine;

/**
 * Plays one level of the catapults game with one of the agents.
 * Usage (from the gvgai folder, see run.sh): Runner <agent> <level> [--visual]
 */
public class Runner {

    public static void main(String[] args) {
        Map<String, String> agents = new LinkedHashMap<>();
        agents.put("dfs", "agents.AgenteProfundidad");
        agents.put("astar", "agents.AgenteAStar");
        agents.put("rtastar", "agents.AgenteRTAStar");
        agents.put("lrtastar", "agents.AgenteLRTAStarK");

        if (args.length < 2 || !agents.containsKey(args[0]) || !args[1].matches("[0-8]")) {
            System.out.println("Usage: ./run.sh <" + String.join("|", agents.keySet()) + "> <level 0-8> [--visual]");
            System.exit(1);
        }

        String game = "../game/catapults2026.txt";
        String level = "../game/catapults2026_lvl" + args[1] + ".txt";
        boolean visuals = args.length > 2 && args[2].equals("--visual");

        // The game is deterministic, so the seed does not change the result
        ArcadeMachine.runOneGame(game, level, visuals, agents.get(args[0]), null, 42, 0);
    }
}
