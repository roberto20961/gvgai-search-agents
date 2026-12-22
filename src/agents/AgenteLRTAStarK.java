package agents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Queue;
import java.util.Collections;
import java.util.LinkedList;

import core.game.Observation;
import core.game.StateObservation;
import core.player.AbstractPlayer;
import ontology.Types;
import ontology.Types.ACTIONS;
import tools.ElapsedCpuTimer;
import tracks.singlePlayer.MetricsProvider;
import tools.Vector2d;

// Nota: Se puede heredar de otras clases personalizadas por el alumnado que hereden de AbstractPlayer para generalizar
// los elementos comunes a todos los algoritmos.

public class AgenteLRTAStarK extends AbstractPlayer 
{
    private static int k = 5;

    private char[][] mapaInicial; // Mapa inicial que vamos a guardar en los estados
    private ArrayList<Vector2d> monedasIniciales; // Posiciones de las monedas iniciales
    private ArrayList<Vector2d> llavesIniciales; // Posiciones de las llaves iniciales
    private ArrayList<Vector2d> catapultasIniciales; // Posiciones de las catapultas iniciales
    private int agenteRow; // Fila inicial del agente
    private int agenteCol; // Columna inicial del agente
    private int rowMeta; // Fila de la meta
    private int colMeta; // Columna de la meta

    private Nodo actual; // Nodo ACTUAL de la búsqueda LRTA*K
    private HashMap<Estado, Integer> h; // Tabla hash para guardar los valores de h de cada estado
    private HashMap<Estado, Nodo> soportes; // Tabla hash que contiene los soportes de los nodos

    private int nodosExpandidos; // Variable que usaremos para contar los nodos expandidos para las métricas
    private int actualizacionesH; // Variable que usaremos para contar el número de actualizaciones de h
    private long tiempoMS; // Variable que usaremos para contar el tiempo en ms de las métricas
    
    public AgenteLRTAStarK(StateObservation stateObs, ElapsedCpuTimer elapsedTimer) 
    {
        super();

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

        this.h = new HashMap<>();
        this.soportes = new HashMap<>();
        Estado estadoInicial = new Estado(agenteRow, agenteCol, false, 0, false, monedasIniciales, llavesIniciales,
                                       catapultasIniciales, mapaInicial, Types.ACTIONS.ACTION_NIL); // Creamos el estado inicial
        actual = new Nodo(estadoInicial); // Creamos el nodo inicial con el estado inicial y lo ponemos como actual
    }

    @Override
    public ACTIONS act(StateObservation stateObs, ElapsedCpuTimer elapsedTimer) 
    {   
        nodosExpandidos++;

        // Si no tenemos ningún posible sucesor, es que vamos a morir
        if (calcularVecinos(actual).isEmpty()) 
        {
            MetricsProvider.getInstance().setNodosExpandidos(nodosExpandidos);
            MetricsProvider.getInstance().setNumAccionesPlan(nodosExpandidos);
            MetricsProvider.getInstance().setNumActualizacionesTabla(actualizacionesH);
            MetricsProvider.getInstance().setTiempoMilisegundos(tiempoMS / 1000000); // Pasamos de nanosegundos a milisegundos
            MetricsProvider.getInstance().printMetrics();
            
            return Types.ACTIONS.ACTION_NIL;
        }

        lookaheadUpdateK(actual, k);

        actual = mejorVecino(actual); // Guardamos el mejor vecino del nodo actual en 'actual'
        
        // Si hemos llegado a la meta o hemos llegado al número máximo de ticks
        if (actual.getEstado().getMeta() || stateObs.getGameTick() == 5000)
        {
            MetricsProvider.getInstance().setNodosExpandidos(nodosExpandidos);
            MetricsProvider.getInstance().setNumAccionesPlan(nodosExpandidos);
            MetricsProvider.getInstance().setNumActualizacionesTabla(actualizacionesH);
            MetricsProvider.getInstance().setTiempoMilisegundos(tiempoMS / 1000000); // Pasamos de nanosegundos a milisegundos
            MetricsProvider.getInstance().printMetrics();
        }

        // Guardamos en nanosegundos, ya que directamente con milisegundos al ser tiempos tan bajos se redondeaba a cero
        tiempoMS += elapsedTimer.elapsedNanos();

        return actual.getLastAccion(); // Devolvemos el movimiento que nos lleva del anterior actual a su mejor vecino y nuevo actual
    }

    public void lookaheadUpdateK(Nodo actual, int k)
    {
        Queue<Nodo> cola = new LinkedList<>();
        cola.add(actual);
        int contador = k - 1;
        
        while(!cola.isEmpty()) // Mientras la cola no esté vacía
        {
            Nodo x = cola.poll(); // Sacamos el primer elemento de la cola

            if (!h.containsKey(x.getEstado())) // Si 'x' no tiene un valor heurístico, le damos el de distancia Manhattan
            {
                x.heuristicaManhattan(rowMeta, colMeta);
                h.put(x.getEstado(), x.getHeuristica());
            }

            Nodo mejorVecinoX = mejorVecino(x); // Calculamos el mejor vecino de 'x'
            soportes.put(x.getEstado(), mejorVecinoX); // Añadimos 'mejorVecinoX' como soporte de 'x'

            boolean propagar = false;

            // Si el valor heurístico de x es menor que su mejor vecino más el coste de llegar a él (uno en este caso)
            if(h.get(x.getEstado()) < h.get(mejorVecinoX.getEstado()) + 1)
            {
                propagar = true;
                actualizacionesH++; 
                h.put(x.getEstado(), h.get(mejorVecinoX.getEstado()) + 1); // Actualizamos la heurística de 'x' con la de su mejor vecino más uno
            }

            if(propagar)
            {
                ArrayList<Nodo> sucesores = calcularVecinos(x); // Calculo los sucesores de 'x'

                for(Nodo sucesor : sucesores) // Iteramos sobre los sucesores de 'x'
                {   
                    // Si el contador es mayor que cero, 'sucesor' tiene soporte y 'x' es soporte de 'sucesor'
                    if(contador > 0 && soportes.containsKey(sucesor.getEstado()) && soportes.get(sucesor.getEstado()).equals(x))
                    {
                        cola.add(sucesor); // Añadimos el sucesor a la cola
                        contador--; // Decrementamos el contador en una unidad
                    }
                }
            }
        }
    }
    
    // Función que calcula los sucesores de 'n'
    ArrayList<Nodo> calcularVecinos(Nodo n)
    {
        Types.ACTIONS[] posiblesAcciones; // Las posibles acciones que podemos hacer desde el nodo n
        ArrayList<Nodo> posiblesHijos = new ArrayList<>(); // Array con los sucesores de n

        // Si estamos volando, solo podemos hacer la acción IDLE
        if(n.getEstado().getVolando() || n.getEstado().getEnTransformacion())
            posiblesAcciones = new Types.ACTIONS[] {Types.ACTIONS.ACTION_NIL};

        // Si no estamos volando, podemos hacer cualquiera de las 4 acciones normales
        else posiblesAcciones = new Types.ACTIONS[] {Types.ACTIONS.ACTION_RIGHT, Types.ACTIONS.ACTION_UP, 
                                                        Types.ACTIONS.ACTION_LEFT, Types.ACTIONS.ACTION_DOWN};
        
        for(Types.ACTIONS accion : posiblesAcciones)
        {
            Estado estadoHijo = new Estado(n.getEstado()); // Copia del estado de 'actual'
            Nodo nodoHijo = new Nodo(estadoHijo, n, accion); // Hijo de 'actual'

            if(nodoHijo.getEstado().simularMovimiento(accion)) // Si podemos realizar 'accion'
            {
                posiblesHijos.add(nodoHijo);
            }
        }

        return posiblesHijos;
    }

    // Función que calcula el mejor vecino de 'n'
    Nodo mejorVecino(Nodo n)
    {
        ArrayList<Integer> f = new ArrayList<>(); // Coste calculado de cada sucesor
        ArrayList<Types.ACTIONS> f_accion = new ArrayList<>(); // Accion asociada a cada coste de f

        ArrayList<Nodo> sucesores = calcularVecinos(n);
        
        for(Nodo nodoHijo : sucesores)
        {
            if(!h.containsKey(nodoHijo.getEstado())) // Si el nodo se visita por primera vez
            {
                nodoHijo.heuristicaManhattan(rowMeta, colMeta); // El valor inicial es el de la heurística Manhattan
                h.put(nodoHijo.getEstado(), nodoHijo.getHeuristica()); // Lo añadimos a 'h'
            }

            f.add(h.get(nodoHijo.getEstado()) + 1); // Calculamos la f del nodo hijo ("+1" porque la distancia es uno siempre)
            f_accion.add(nodoHijo.getLastAccion());
        }

        // Si no tenemos ninguna acción válida, vamos a morir
        if(f.isEmpty()) return n; // Devolvemos el mismo nodo para saber que tenemos que parar el algoritmo
        
        int primer_min = Collections.min(f); // El valor mínimo de f de los sucesores
        int indiceZ = f.indexOf(primer_min); // Indice del ArrayList del valor mínimo de los sucesores (para conseguir su acción)
        Types.ACTIONS z = f_accion.get(indiceZ); // La acción que tiene el valor mínimo de f

        Estado mejorEstado = new Estado(n.getEstado()); // Estado del mejor vecino
        Nodo mejor = new Nodo(mejorEstado, n, z); // Nodo del mejor vecino
        mejor.getEstado().simularMovimiento(z); // Simulamos el movimiento 'z' en el mejor vecino

        return mejor;
    }
}