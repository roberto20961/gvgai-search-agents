package agents;

import java.util.ArrayList;
import java.util.HashMap;

import core.game.Observation;
import core.game.StateObservation;
import core.player.AbstractPlayer;
import ontology.Types;
import ontology.Types.ACTIONS;
import tools.ElapsedCpuTimer;
import tracks.singlePlayer.MetricsProvider;
import tools.Vector2d;
import java.util.PriorityQueue;

// Nota: Se puede heredar de otras clases personalizadas por el alumnado que hereden de AbstractPlayer para generalizar
// los elementos comunes a todos los algoritmos.

public class AgenteAStar extends AbstractPlayer
{
    private ArrayList<Types.ACTIONS> plan; // Plan calculado
    private boolean hayPlan; // Indica si se ha calculado ya el plan o no

    private char[][] mapaInicial; // Mapa inicial que vamos a guardar en los estados
    private ArrayList<Vector2d> monedasIniciales; // Posiciones de las monedas iniciales
    private ArrayList<Vector2d> llavesIniciales; // Posiciones de las llaves iniciales
    private ArrayList<Vector2d> catapultasIniciales; // Posiciones de las catapultas iniciales
    private int agenteRow; // Fila inicial del agente
    private int agenteCol; // Columna inicial del agente
    private int rowMeta; // Fila de la meta
    private int colMeta; // Columna de la meta

    private Nodo nodoRaiz; // Nodo raíz de la búsqueda A*
    private HashMap<Estado, Nodo> cerrados; // CERRADOS (Nodos visitados)
    private PriorityQueue<Nodo> abiertos; // ABIERTOS (Nodos pendientes de ser visitado)

    private int nodosExpandidos; // Variable que usaremos para contar los nodos expandidos para las métricas

    public AgenteAStar(StateObservation stateObs, ElapsedCpuTimer elapsedTimer) 
    {
        super();

        this.plan = new ArrayList<>(); // Inicializamos el plan vacío
        this.hayPlan = false; // Todavía no tenemos un plan
        this.monedasIniciales = new ArrayList<>();
        this.llavesIniciales = new ArrayList<>();
        this.catapultasIniciales = new ArrayList<>();

        Vector2d fescala = new Vector2d( // Factor de escala para pasar de píxeles a cuadrícula del mapa
            stateObs.getWorldDimension().width / stateObs.getObservationGrid().length,
            stateObs.getWorldDimension().height / stateObs.getObservationGrid()[0].length);
        
        Vector2d posAgente = stateObs.getAvatarPosition(); // Posición del agente en píxeles
        this.agenteCol = (int) Math.floor(posAgente.x / fescala.x); // Dividimos por el fescala para sacar posición cuadriculada
        this.agenteRow = (int) Math.floor(posAgente.y / fescala.y);

        // Comenzamos con la traducción de 'getObservationGrid()' a nuestra representación del mapa
        ArrayList<Observation>[][] grid = stateObs.getObservationGrid(); // Representación del mapa interno de GVGAI
        int ancho = grid.length; // Número de columnas de 'grid'
        int alto = grid[0].length; // Número de filas de 'grid'

        this.mapaInicial = new char[alto][ancho]; // Inicializamos la matriz de nuestra representación del mapa

        for (int x = 0; x < ancho; x++){
            for (int y = 0; y < alto; y++)
            {
                ArrayList<Observation> objetos = grid[x][y];
                char caracterCasilla = '_'; // Por defecto es suelo vacío
                boolean esAgua = false;
                boolean hayMoneda = false;

                for (Observation obs : objetos)
                {
                    switch (obs.itype) 
                    {
                        case 0:  caracterCasilla = 'w'; break; // Muro
                        case 3:  esAgua = true; break; // Agua
                        case 18:
                            this.colMeta = x; // Guardamos la columna de la meta
                            this.rowMeta = y; // Guardamos la fila de la meta
                            caracterCasilla = 'g'; 
                            break; // Portal meta
                        case 16: // Llave
                            caracterCasilla = 'k';
                            llavesIniciales.add(new Vector2d(x, y)); // Añadimos la llave a las llavesIniciales
                            break;
                        case 15: // Moneda
                            hayMoneda = true; 
                            monedasIniciales.add(new Vector2d(x, y)); // Añadimos la moneda a las monedasIniciales
                            break;
                        case 7: // Catapulta Este (0)
                            caracterCasilla = '0'; 
                            catapultasIniciales.add(new Vector2d(x, y)); // Añadimos la catapulta a las catapultasIniciales
                            break;
                        case 5: // Catapulta Sur (1)
                            caracterCasilla = '1'; 
                            catapultasIniciales.add(new Vector2d(x, y)); // Añadimos la catapulta a las catapultasIniciales
                            break;
                        case 6: // Catapulta Norte (2)
                            caracterCasilla = '2'; 
                            catapultasIniciales.add(new Vector2d(x, y)); // Añadimos la catapulta a las catapultasIniciales
                            break;
                        case 8: // Catapulta Oeste (3)
                            caracterCasilla = '3'; 
                            catapultasIniciales.add(new Vector2d(x, y)); // Añadimos la catapulta a las catapultasIniciales
                            break;
                    }
                }

                if (caracterCasilla == '_') // Si no hemos encontrado ninguna casilla diferente al suelo
                {
                    if (hayMoneda && esAgua) caracterCasilla = 'm'; // Moneda en agua
                    else if (hayMoneda && !esAgua) caracterCasilla = 'c'; // Moneda en suelo
                    else if (esAgua) caracterCasilla = '.'; // Solo agua, sin monedas ni llaves
                }
                
                this.mapaInicial[y][x] = caracterCasilla; // Guardamos el caracter en nuestra representación del mapa
            }
        }

        // Preparamos CERRADOS, ABIERTOS y el nodo inicial raíz
        this.cerrados = new HashMap<>();
        this.abiertos = new PriorityQueue<Nodo>((a, b) -> {
            int cmpF = Double.compare(a.getF(), b.getF()); // Primero comparamos el valor de 'f'
            if(cmpF != 0) return cmpF; // Si no hay empate en la 'f'
            int cmpH = Integer.compare(a.getHeuristica(), b.getHeuristica()); // Si hay empate en la 'f', comparamos la 'h'
            if(cmpH != 0) return cmpH; // Si no hay empate en la 'h'
            return Integer.compare(a.getOrdenInsercion(), b.getOrdenInsercion()); // Si hay empate en la 'h', comparamos por antiguedad
        });

        Estado estadoRaiz = new Estado(agenteRow, agenteCol, false, 0, false, monedasIniciales, llavesIniciales,
                                       catapultasIniciales, mapaInicial, Types.ACTIONS.ACTION_NIL); // Creamos el estado inicial
        nodoRaiz = new Nodo(estadoRaiz); // Creamos el nodo inicial con el estado inicial
    }

    @Override
    public ACTIONS act(StateObservation stateObs, ElapsedCpuTimer elapsedTimer) 
    {
        if(!hayPlan)
        {
            nodoRaiz.heuristicaManhattan(rowMeta, colMeta); // Calculamos la heurística del nodo inicial
            abiertos.add(nodoRaiz); // Añadimos el nodo inicial a abiertos
            AStar(); // Llamamos al algoritmo A*
            hayPlan = true; // Cuando acabe AStar, marcamos que tenemos plan
            MetricsProvider.getInstance().setTiempoMilisegundos(elapsedTimer.elapsedMillis());
            MetricsProvider.getInstance().printMetrics(); // Imprimimos las métricas conseguidas
        }

        if(hayPlan && !plan.isEmpty()) // Si hay plan y quedan acciones por hacer
        {   
            return plan.remove(0); // Devolvemos la acción y la borramos
        }

        return ACTIONS.ACTION_NIL;
    }

    void AStar()
    {
        while(!abiertos.isEmpty())
        {
            Nodo actual = abiertos.poll(); // Guardamos el nodo con menor valor de f y lo sacamos de ABIERTOS
            nodosExpandidos++;
            cerrados.put(actual.getEstado(), actual); // Añadimos el estado del nodo actual a CERRADOS

            if(actual.getEstado().getMeta()) // Si hemos llegado a un portal con llave
            {
                MetricsProvider.getInstance().setNodosExpandidos(nodosExpandidos); // Guardamos los nodos expandidos
                MetricsProvider.getInstance().setNodosAbiertos(abiertos.size()); // Guardamos los nodos en ABIERTOS
                MetricsProvider.getInstance().setNodosCerrados(cerrados.size()); // Guardamos los nodos en CERRADOS
                reconstruirCamino(actual); // Construimos el plan siguiendo los padres hasta el nodo inicial
                break; // Paramos la búsqueda recursiva
            }

            Types.ACTIONS[] posiblesAcciones; // Las posibles acciones que podemos hacer desde el nodo n
        
            // Si estamos volando, solo podemos hacer la acción IDLE
            if(actual.getEstado().getVolando() || actual.getEstado().getEnTransformacion())
                posiblesAcciones = new Types.ACTIONS[] {Types.ACTIONS.ACTION_NIL};

            // Si no estamos volando, podemos hacer cualquiera de las 4 acciones normales
            else posiblesAcciones = new Types.ACTIONS[] {Types.ACTIONS.ACTION_RIGHT, Types.ACTIONS.ACTION_UP, 
                                                         Types.ACTIONS.ACTION_LEFT, Types.ACTIONS.ACTION_DOWN};

            for(Types.ACTIONS accion : posiblesAcciones) // Iteramos sobre las posibles acciones del nodo actual
            {
                Estado estadoHijo = new Estado(actual.getEstado()); // Copia del estado de 'actual'
                Nodo nodoHijo = new Nodo(estadoHijo, actual, accion); // Hijo de 'actual'

                if(nodoHijo.getEstado().simularMovimiento(accion)) // Si la accion del hijo se puede realizar
                {   
                    nodoHijo.heuristicaManhattan(rowMeta, colMeta); // Actualizamos el valor heurístico
                    // Si el nuevo hijo está en CERRADOS
                    if(cerrados.containsKey(nodoHijo.getEstado()))
                    {
                        Nodo n = cerrados.get(nodoHijo.getEstado()); // Guardamos el hijo encontrado en CERRADOS

                        if(nodoHijo.getCoste() < n.getCoste()) // Si hemos llegado con un menor coste (menor g)
                        {
                            cerrados.remove(n.getEstado()); // Quitamos el nodo anterior y su estado
                            abiertos.add(nodoHijo); // Añadimos el nuevo hijo con menor coste a abiertos
                        }
                    }
                    // Si el nuevo hijo no está en CERRADOS ni ABIERTOS
                    else if(!cerrados.containsKey(nodoHijo.getEstado()) && !abiertos.contains(nodoHijo)) 
                    {
                        abiertos.add(nodoHijo); // Añadimos el hijo a abiertos
                    }
                    // Buscamos si el nuevo hijo está en ABIERTOS
                    else
                    {
                        for(Nodo n : abiertos)
                        {
                            if(n.getEstado().equals(nodoHijo.getEstado())) // Si encontramos el nuevo hijo
                            {
                                if(nodoHijo.getCoste() < n.getCoste()) // Si el camino actual es menor que el antiguo
                                {
                                    abiertos.remove(n); // Quitamos el nodo anterior
                                    abiertos.add(nodoHijo); // Añadimos el nuevo nodo con camino con coste menor
                                }

                                break; // Salimos del bucle for
                            }
                        }
                    }
                }
            }
        }
    }

    public void reconstruirCamino(Nodo meta)
    {
        Nodo n = meta;
        
        while(n.getPadre() != null) // Mientras que no lleguemos al nodo de inicio
        {
            Types.ACTIONS lastAccion = n.getLastAccion(); // Miramos cuál ha sido la última acción del nodo n
            plan.add(0, lastAccion); // La añadimos al plan al principio del ArrayList
            
            n = n.getPadre(); // Actualizamos n con su padre
        }

        MetricsProvider.getInstance().setNumAccionesPlan(plan.size()); // Guardamos el número de acciones del plan
    }
}