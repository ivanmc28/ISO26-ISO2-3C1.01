package pacientes;

public class Paciente {
    private String dni;
    private String nombre;
    private String apellido;
    private Integer edad;
    private String telefono;
    private final boolean activo;

    public Paciente() {
        this(null, null, null, null, null);
    }

    public Paciente(String dni, String nombre, String apellido, Integer edad, String telefono) {
        this(dni, nombre, apellido, edad, telefono, true);
    }

    Paciente(String dni, String nombre, String apellido, Integer edad, String telefono, boolean activo) {
        this.dni = dni;
        this.nombre = nombre;
        this.apellido = apellido;
        this.edad = edad;
        this.telefono = telefono;
        this.activo = activo;
    }

    public boolean estaActivo() {
        return activo;
    }

    public String getDni() {
        return dni;
    }

    public void setDni(String dni) {
        this.dni = dni;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getApellido() {
        return apellido;
    }

    public void setApellido(String apellido) {
        this.apellido = apellido;
    }

    public Integer getEdad() {
        return edad;
    }

    public void setEdad(Integer edad) {
        this.edad = edad;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }
}
