package agents;

import ontology.Types;

public class Nodo{
    private Estado estado; // Estado actual del nodo
    private Nodo padre; // Padre del nodo
    private Types.ACTIONS lastAccion; // Última acción realizada para llegar del padre al nodo
    private int profundidad;
    private int coste; // Variable que contendrá g(n)
    private int heuristica; // Variable que contendrá h(n)
    private static int contadorGlobal = 0; // Contador global de orden de inserción en ABIERTOS
    private int ordenInsercion; // Valor único del contador global para cada nodo al ser insertado en ABIERTOS

    // Constructor para el nodo raíz
    public Nodo(Estado estado)
    {
        this.estado = estado;
        this.padre = null;
        this.lastAccion = Types.ACTIONS.ACTION_NIL;
        this.profundidad = 0;
        this.coste = 0;
        this.heuristica = 0;
        this.ordenInsercion = contadorGlobal++; // Actualizamos el contador y damos un valor único al nodo
    }

    // Constructor para cualquier otro nodo
    public Nodo(Estado estado, Nodo padre, Types.ACTIONS _lastAction) {
        this.estado = estado;
        this.padre = padre;
        this.lastAccion = _lastAction;
        this.profundidad = padre.getProfundidad() + 1;
        this.coste = padre.getCoste() + 1;         
        this.heuristica = 0; // La calcularemos más adelante con el método 'heuristicaManhattan'
        this.ordenInsercion = contadorGlobal++; // Actualizamos el contador y damos un valor único al nodo
    }

    // Varios getters
    public Estado getEstado()
    { 
        return estado; 
    }

    public Nodo getPadre()
    { 
        return padre; 
    }
    
    public int getProfundidad()
    { 
        return profundidad; 
    }
    public int getCoste() 
    { 
        return coste; 
    }
    public int getHeuristica()
    { 
        return heuristica; 
    }
    
    public double getF()
    { 
        return coste + heuristica; 
    }

    public Types.ACTIONS getLastAccion()
    { 
        return lastAccion; 
    }

    public int getOrdenInsercion()
    {
        return ordenInsercion;
    }

    // Sobrecarga para que funcione bien la búsqueda del nodo en ABIERTOS, ya que solo nos interesa el estado
    @Override
    public boolean equals(Object obj)
    {
        if(this == obj) return true; // Si nos comparamos con nosotros mismos

        if (obj == null || getClass() != obj.getClass()) return false; // Si no es nulo y es también de clase Estado
        Nodo otro = (Nodo) obj; // Hacemos un cast

        return estado.equals(otro.getEstado());
    }

    // Función heurística
    void heuristicaManhattan(int rowMeta, int colMeta)
    {
        heuristica = Math.abs(this.getEstado().getRow() - rowMeta) + Math.abs(this.getEstado().getCol() - colMeta);
    }
}