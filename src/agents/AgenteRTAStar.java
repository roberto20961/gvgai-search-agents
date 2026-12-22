package agents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Collections;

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

public class AgenteRTAStar extends AbstractPlayer 
{
    private char[][] mapaInicial; // Mapa inicial que vamos a guardar en los estados
    private ArrayList<Vector2d> monedasIniciales; // Posiciones de las monedas iniciales
    private ArrayList<Vector2d> llavesIniciales; // Posiciones de las llaves iniciales
    private ArrayList<Vector2d> catapultasIniciales; // Posiciones de las catapultas iniciales
    private int agenteRow; // Fila inicial del agente
    private int agenteCol; // Columna inicial del agente
    private int rowMeta; // Fila de la meta
    private int colMeta; // Columna de la meta

    private Nodo actual; // Nodo ACTUAL de la búsqueda RTA*
    private HashMap<Estado, Integer> h; // Tabla hash para guardar los valores de h de cada estado

    private int nodosExpandidos; // Variable que usaremos para contar los nodos expandidos para las métricas
    private long tiempoMS; // Variable que usaremos para contar el tiempo en ms de las métricas

    public AgenteRTAStar(StateObservation stateObs, ElapsedCpuTimer elapsedTimer) 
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
        Estado estadoInicial = new Estado(agenteRow, agenteCol, false, 0, false, monedasIniciales, llavesIniciales,
                                       catapultasIniciales, mapaInicial, Types.ACTIONS.ACTION_NIL); // Creamos el estado inicial
        actual = new Nodo(estadoInicial); // Creamos el nodo inicial con el estado inicial y lo ponemos como actual
    }

    @Override
    public ACTIONS act(StateObservation stateObs, ElapsedCpuTimer elapsedTimer) 
    {   
        nodosExpandidos++;

        Types.ACTIONS[] posiblesAcciones; // Las posibles acciones que podemos hacer desde el nodo n
        ArrayList<Integer> f = new ArrayList<>(); // Coste calculado de cada sucesor
        ArrayList<Types.ACTIONS> f_accion = new ArrayList<>(); // Accion asociada a cada coste de f
    
        // Si estamos volando, solo podemos hacer la acción IDLE
        if(actual.getEstado().getVolando() || actual.getEstado().getEnTransformacion())
            posiblesAcciones = new Types.ACTIONS[] {Types.ACTIONS.ACTION_NIL};

        // Si no estamos volando, podemos hacer cualquiera de las 4 acciones normales
        else posiblesAcciones = new Types.ACTIONS[] {Types.ACTIONS.ACTION_RIGHT, Types.ACTIONS.ACTION_UP, 
                                                        Types.ACTIONS.ACTION_LEFT, Types.ACTIONS.ACTION_DOWN};
        
        for(Types.ACTIONS accion : posiblesAcciones)
        {
            Estado estadoHijo = new Estado(actual.getEstado()); // Copia del estado de 'actual'
            Nodo nodoHijo = new Nodo(estadoHijo, actual, accion); // Hijo de 'actual'

            if(nodoHijo.getEstado().simularMovimiento(accion)) // Si podemos realizar 'accion'
            {
                if(!h.containsKey(nodoHijo.getEstado())) // Si el nodo se visita por primera vez
                {
                    nodoHijo.heuristicaManhattan(rowMeta, colMeta); // El valor inicial es el de la heurística Manhattan
                    h.put(nodoHijo.getEstado(), nodoHijo.getHeuristica()); // Lo añadimos a 'h'
                }

                f.add(h.get(nodoHijo.getEstado()) + 1); // Calculamos la f del nodo hijo ("+1" porque la distancia es uno siempre)
                f_accion.add(accion);
            }
        }

        if(f.isEmpty()) // Si no tenemos ninguna acción válida, vamos a morir
        {
            MetricsProvider.getInstance().setNodosExpandidos(nodosExpandidos);
            MetricsProvider.getInstance().setNumAccionesPlan(nodosExpandidos);
            MetricsProvider.getInstance().setTiempoMilisegundos(tiempoMS / 1000000); // Pasamos de ns a ms
            MetricsProvider.getInstance().printMetrics();
            return Types.ACTIONS.ACTION_NIL;
        }

        int primer_min = Collections.min(f); // El valor mínimo de f de los sucesores
        int indiceZ = f.indexOf(primer_min); // Indice del ArrayList del valor mínimo de los sucesores (para conseguir su acción)
        Types.ACTIONS z = f_accion.get(indiceZ); // La acción que tiene el valor mínimo de f

        f.remove(indiceZ); // Eliminamos el valor mínimo de f para buscar el segundo mínimo
        f_accion.remove(indiceZ); // Eliminamos la acción con valor mínimo de f

        int segundo_min; // El valor mínimo de f de los sucesores-{z}
        if(f.isEmpty()) segundo_min = primer_min; // Si al quitar el primer mínimo no queda ningún elemento en f
        else segundo_min = Collections.min(f); // Si quedan elemenos en f

        // Si el nodo actual no está en h, lo metemos con su heurística Manhattan
        if (!h.containsKey(actual.getEstado()))
        {
            actual.heuristicaManhattan(rowMeta, colMeta);
            h.put(actual.getEstado(), actual.getHeuristica());
        }
        int max_h = Math.max(h.get(actual.getEstado()), segundo_min); // Valor máximo entre h actual y segundo mínimo de los hijos
        h.put(actual.getEstado(), max_h); // Actualizamos el valor de h del nodo actual

        Estado estadoNewActual = new Estado(actual.getEstado()); // Estado del nuevo nodo 'actual'
        Nodo newActual = new Nodo(estadoNewActual, actual, z); // Nuevo nodo 'actual'
        newActual.getEstado().simularMovimiento(z); // Simulamos la mejor acción z
        actual = newActual; // Actualizamos 'actual'

        // Si hemos llegado a la meta o hemos agotado los ticks por bucle infinito  
        if (actual.getEstado().getMeta() || stateObs.getGameTick() == 5000)
        {
            MetricsProvider.getInstance().setNodosExpandidos(nodosExpandidos);
            MetricsProvider.getInstance().setNumAccionesPlan(nodosExpandidos);
            MetricsProvider.getInstance().setTiempoMilisegundos(tiempoMS / 1000000); // Pasamos de ns a ms
            MetricsProvider.getInstance().printMetrics();
        }

        // Guardamos en nanosegundos, ya que directamente con milisegundos al ser tiempos tan bajos se redondeaba a cero
        tiempoMS += elapsedTimer.elapsedNanos();

        return z; // Devolvemos la mejor acción
    }  
}
