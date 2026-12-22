package agents;

import ontology.Types;
import java.util.ArrayList;
import tools.Vector2d;

public class Estado
{
    private int row; // Fila en la que se encuentra el agente
    private int col; // Columna en la que se encuentra el agente
    private boolean volando; // Indica si el agente está volando (true) o no (false)
    private Types.ACTIONS direccionVuelo; // Indica en la dirección que está volando el agente
    private boolean enTransformacion; // Indica si el agente se está transformando o cogiendo una catapulta en vuelo
    private int monedas; // Indica el número de monedas en el inventario
    private boolean llaveConseguida; // Indica si hemos conseguido la llave (true) o no (false)
    private ArrayList<Vector2d> monedasPendientes; // Indica las posiciones de las monedas que aún no han sido recogidas
    private ArrayList<Vector2d> llavesPendientes; // Indica las posiciones de las llaves que aún no han sido recogidas
    private ArrayList<Vector2d> catapultasPendientes; // Indica las posiciones de las catapultas que aún no han sido recogidas
    private char[][] mapa; // Representación del mapa de la partida

    // Constructor básico
    public Estado(int _row, int _col, boolean _volando, int _monedas, boolean _llaveConseguida, ArrayList<Vector2d> _monedasPendientes,
                  ArrayList<Vector2d> _llavesPendientes, ArrayList<Vector2d> _catapultasPendientes, char[][] _mapa, Types.ACTIONS _direccionVuelo)
    {
        this.row = _row;
        this.col = _col;
        this.volando = _volando;
        this.enTransformacion = false;
        this.monedas = _monedas;
        this.llaveConseguida = _llaveConseguida;
        // Para los ArrayList hacemos copias profundas
        this.monedasPendientes = new ArrayList<>(_monedasPendientes);
        this.llavesPendientes = new ArrayList<>(_llavesPendientes);
        this.catapultasPendientes = new ArrayList<>(_catapultasPendientes);
        this.mapa = _mapa;
        this.direccionVuelo = _direccionVuelo;
    }

    // Constructor de copia
    public Estado(Estado otro)
    {
        this.row = otro.row;
        this.col = otro.col;
        this.volando = otro.volando;
        this.enTransformacion = otro.enTransformacion;
        this.monedas = otro.monedas;
        this.llaveConseguida = otro.llaveConseguida;
        this.direccionVuelo = otro.direccionVuelo;
        // Para los ArrayList hacemos copias profundas
        this.monedasPendientes = new ArrayList<>(otro.monedasPendientes);
        this.llavesPendientes = new ArrayList<>(otro.llavesPendientes);
        this.catapultasPendientes = new ArrayList<>(otro.catapultasPendientes);
        this.mapa = otro.mapa;
    }

    public boolean simularMovimiento(Types.ACTIONS accion)
    {   
        if(enTransformacion) // Si estamos convirtiéndonos en murciélago o cogiendo otra catapulta en vuelo
        {
            if(accion != Types.ACTIONS.ACTION_NIL) return false; // Si no es la acción NIL, invalidamos el movimiento
            enTransformacion = false;
            if(!volando) volando = true; // Si es una tranformacion a murciélago, activamos volando (si es cambio de catapulta, nada)
            return true;
        }

        int nRow = this.row, nCol = this.col; // Posicion final de la simulación del movimiento 'accion'

        if(!volando) // Si no estamos volando, los movimientos son normales
        {
            if(accion == Types.ACTIONS.ACTION_RIGHT) nCol++; // Si es hacia la derecha, sumamos 1 a la columna
            else if(accion == Types.ACTIONS.ACTION_UP) nRow--; // Si es hacia arriba, restamos 1 a la fila
            else if(accion == Types.ACTIONS.ACTION_LEFT) nCol--; // Si es hacia la izquierda, restamos 1 a la columna
            else if(accion == Types.ACTIONS.ACTION_DOWN) nRow++; // Si es hacia abajo, sumamos 1 a la fila
        } 
        else // Si estamos volando, solo podemos aceptar en 'accion' el valor NIL
        {
            if(accion == Types.ACTIONS.ACTION_NIL)  // Si recibimos NIL, nos movemos a donde indique 'direccionVuelo'
            {
                if(direccionVuelo == Types.ACTIONS.ACTION_RIGHT) nCol++; // Si es hacia la derecha, sumamos 1 a la columna
                else if(direccionVuelo == Types.ACTIONS.ACTION_UP) nRow--; // Si es hacia arriba, restamos 1 a la fila
                else if(direccionVuelo == Types.ACTIONS.ACTION_LEFT) nCol--; // Si es hacia la izquierda, restamos 1 a la columna
                else if(direccionVuelo == Types.ACTIONS.ACTION_DOWN) nRow++; // Si es hacia abajo, sumamos 1 a la fila
            }
            else return false;
        }
        
        // Si nos salimos de los límites del mapa (aunque no debería ser posible porque está rodeado de obstáculos)
        if(nRow < 0 || nRow >= mapa.length || nCol < 0 || nCol >= mapa[0].length) return false;

        char new_casilla = mapa[nRow][nCol]; // Casilla a la que queremos simular el movimiento

        if(!volando) // Si no estamos volando
        {
            // Si intentamos movernos hacia un muro, invalidamos el movimiento
            if(new_casilla == 'w') return false;

            // Si intentamos movernos hacia el agua sin estar volando, invalidamos el movimiento
            if(new_casilla == '.') return false;

            // Si intentamos movernos hacia una moneda en el agua sin estar volando, invalidamos el movimiento
            if(new_casilla == 'm') return false;

            // Si intentamos movernos hacia el portal sin tener la llave, invalidamos el movimiento
            if(new_casilla == 'g' && !llaveConseguida) return false;

            // Si intentamos movernos hacia una moneda
            if(new_casilla == 'c') 
            {
                if(monedas < 5) // Si no tenemos ya 5 monedas en el inventario
                {
                    // Al tener un mapa estático, hay que guardar info de las monedas que siguen disponibles
                    for(int i = 0; i < monedasPendientes.size(); i++)
                    {   
                        Vector2d m = monedasPendientes.get(i);

                        // Si la moneda de la casilla a la que nos queremos mover sigue disponible
                        if(m.x == nCol && m.y == nRow)
                        {
                            monedas++;
                            monedasPendientes.remove(i); // Borramos la moneda de monedas disponibles
                            break;
                        }
                    }
                }
                row = nRow; // Hacemos el movimiento, ya que es válido
                col = nCol;
                return true;
            }

            // Si intentamos movernos hacia una llave, la guardamos
            if(new_casilla == 'k')
            {
                // Al tener un mapa estático, hay que guardar info de las llaves que siguen disponibles
                for(int i = 0; i < llavesPendientes.size(); i++)
                {   
                    Vector2d ll = llavesPendientes.get(i);

                    // Si la llave de la casilla a la que nos queremos mover sigue disponible
                    if(ll.x == nCol && ll.y == nRow)
                    {
                        llaveConseguida = true;
                        llavesPendientes.remove(i); // Borramos la llave de llaves disponibles
                        break;
                    }
                }
                
                row = nRow; // Hacemos el movimiento, ya que es válido
                col = nCol;
                return true;
            }

            // Si intentamos movernos hacia una catapulta sin estar volando
            if((new_casilla == '0' || new_casilla == '1' || new_casilla == '2' || new_casilla == '3'))
            {
                for(int i = 0; i < catapultasPendientes.size(); i++) // Iteramos sobre las catapultas pendientes
                {
                    Vector2d c = catapultasPendientes.get(i);

                    if(c.x == nCol && c.y == nRow) // Si la casilla a la que nos queremos mover es una catapulta
                    {   
                        if(monedas > 0) // Si tenemos monedas
                        {
                            monedas--; // Restamos una moneda por usar la catapulta
                            enTransformacion = true; // Marcamos que hemos empezado la transformación
                            catapultasPendientes.remove(i); // Borramos la catapulta de pendientes

                            // Dependiendo de que catapulta cojamos, la dirección del vuelo cambiará
                            if(new_casilla == '0') direccionVuelo = Types.ACTIONS.ACTION_RIGHT;
                            else if(new_casilla == '1') direccionVuelo = Types.ACTIONS.ACTION_DOWN;
                            else if(new_casilla == '2') direccionVuelo = Types.ACTIONS.ACTION_UP;
                            else if(new_casilla == '3') direccionVuelo = Types.ACTIONS.ACTION_LEFT;

                            break;
                        }
                        else return false; // SI no tenemos monedas, invalidamos el movimiento
                    }
                }
                
                row = nRow; // Hacemos el movimiento, ya que es válido
                col = nCol;
                return true;
            }
        }
        else // Si estamos volando
        {
            // Si intentamos movernos hacia una moneda (ya sea agua o tierra) (si no tenemos el inventario lleno la guardamos)
            if((new_casilla == 'c' || new_casilla == 'm'))
            {
                if(monedas < 5) // Si no tenemos ya 5 monedas en el inventario
                {
                    // Al tener un mapa estático, hay que guardar info de las monedas que siguen disponibles
                    for(int i = 0; i < monedasPendientes.size(); i++)
                    {   
                        Vector2d m = monedasPendientes.get(i);

                        // Si la moneda de la casilla a la que nos queremos mover sigue disponible
                        if(m.x == nCol && m.y == nRow)
                        {
                            monedas++;
                            monedasPendientes.remove(i); // Borramos la moneda de monedas disponibles
                            break;
                        }
                    }
                }
                row = nRow; // Hacemos el movimiento, ya que es válido
                col = nCol;
                return true;
            }

            // Si intentamos movernos hacia una llave, la guardamos
            if(new_casilla == 'k')
            {
                // Al tener un mapa estático, hay que guardar info de las llaves que siguen disponibles
                for(int i = 0; i < llavesPendientes.size(); i++)
                {   
                    Vector2d ll = llavesPendientes.get(i);

                    // Si la llave de la casilla a la que nos queremos mover sigue disponible
                    if(ll.x == nCol && ll.y == nRow)
                    {
                        llaveConseguida = true;
                        llavesPendientes.remove(i); // Borramos la llave de llaves disponibles
                        break;
                    }
                }
                
                row = nRow; // Hacemos el movimiento, ya que es válido
                col = nCol;
                return true;
            }

            // Si llegamos a la meta con una llave conseguida
            if(new_casilla == 'g' && llaveConseguida) 
            {   
                row = nRow; // Hacemos el movimiento, ya que es válido
                col = nCol;
                return true;
            }

            // Si cogemos una catapulta en el vuelo, cambiamos la dirección del vuelo sin usar monedas
            if((new_casilla == '0' || new_casilla == '1' || new_casilla == '2' || new_casilla == '3'))
            {
                for(int i = 0; i < catapultasPendientes.size(); i++) // Iteramos sobre las catapultas pendientes
                {
                    Vector2d c = catapultasPendientes.get(i);

                    if(c.x == nCol && c.y == nRow) // Si la casilla a la que nos queremos mover es una catapulta
                    {   
                        catapultasPendientes.remove(i); // Borramos la catapulta de pendientes
                        enTransformacion = true; // Activamos para tener la acción NIL necesaria al cambiar de catapulta

                        // Dependiendo de que catapulta cojamos, la dirección del vuelo cambiará
                        if(new_casilla == '0') direccionVuelo = Types.ACTIONS.ACTION_RIGHT;
                        else if(new_casilla == '1') direccionVuelo = Types.ACTIONS.ACTION_DOWN;
                        else if(new_casilla == '2') direccionVuelo = Types.ACTIONS.ACTION_UP;
                        else if(new_casilla == '3') direccionVuelo = Types.ACTIONS.ACTION_LEFT;

                        break;
                    }
                }
                
                row = nRow; // Hacemos el movimiento, ya que es válido
                col = nCol;
                return true;
            }

            // Si nos chocamos con un muro o con la meta sin tener la llave
            if(new_casilla == 'w' || (new_casilla == 'g' && !llaveConseguida))
            {   
                // Si lo que tenemos debajo es agua o una moneda en el agua, no podemos hacer el movimiento
                if(mapa[row][col] != '.' && mapa[row][col] != 'm')
                {
                    volando = false;
                    return true;
                }
                else return false;
            }
        }

        // Si no ha saltado ningún if anterior, es que el movimiento intentado es válido por el suelo
        row = nRow;
        col = nCol;
        return true;
    }

    public boolean getVolando()
    { 
        return volando; // Getter de ver si el agente está volando
    }

    public boolean getEnTransformacion()
    {
        return enTransformacion; // Getter de ver si el agente esta en transformación
    }

    public boolean getMeta()
    {
        return (mapa[row][col] == 'g' && llaveConseguida); // Getter para ver si hemos ganado
    }

    public int getRow()
    {
        return row;
    }

    public int getCol()
    {
        return col;
    }

    // La sobrecarga de este operador es necesaria, ya que en caso de colisión, hashMap la necesita para funcionar correctamente
    @Override
    public boolean equals(Object obj)
    {
        if(this == obj) return true; // Si nos comparamos con nosotros mismos

        if (obj == null || getClass() != obj.getClass()) return false; // Si no es nulo y es también de clase Estado
        Estado otro = (Estado) obj; // Hacemos un cast

        // Comprobamos si los dos estados son iguales (comparando el contenido de las listas)
            return row == otro.row && col == otro.col && 
                volando == otro.volando && (!volando || direccionVuelo == otro.direccionVuelo) &&
                enTransformacion == otro.enTransformacion && // NUEVO
                llaveConseguida == otro.llaveConseguida && 
                monedas == otro.monedas &&
                monedasPendientes.size() == otro.monedasPendientes.size() &&
                monedasPendientes.containsAll(otro.monedasPendientes) &&
                llavesPendientes.size() == otro.llavesPendientes.size() &&
                llavesPendientes.containsAll(otro.llavesPendientes) && 
                catapultasPendientes.size() == otro.catapultasPendientes.size() &&
                catapultasPendientes.containsAll(otro.catapultasPendientes);
    }

    // Esta función nos calcula un código hash a partir de las variables del Estado, y en caso de coincidir el hash de dos estados,
    // deberemos comprobar con la función 'equals', ya que este hash puede tener colisiones.
    @Override
    public int hashCode()
    {
        int hash = 7;
        hash = 31 * hash + this.row;
        hash = 31 * hash + this.col;
        hash = 31 * hash + (this.volando ? 1 : 0);
        hash = 31 * hash + (this.enTransformacion ? 1 : 0);
        hash = 31 * hash + this.monedas;
        hash = 31 * hash + (this.llaveConseguida ? 1 : 0);
        hash = 31 * hash + this.monedasPendientes.size();
        hash = 31 * hash + this.llavesPendientes.size();
        hash = 31 * hash + this.catapultasPendientes.size();
        
        return hash;
    }
}