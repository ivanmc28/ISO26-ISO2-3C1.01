# ISO26-ISO2-3C1.01

## Ejecutar la aplicación de Admisión

### Compilar y comprobar las pruebas

Desde la raíz del repositorio:

```powershell
mvn verify
```

### Iniciar el servidor

En una terminal PowerShell, desde la raíz:

```powershell
java -cp "servidor/target/servidor-1.0.0-SNAPSHOT.jar;integracion/target/integracion-0.1.0-SNAPSHOT.jar" pacientes.web.ServidorAdmision
```

Mantén esta terminal abierta. El servidor escucha en `127.0.0.1:8080`.

### Iniciar el cliente JavaFX

En una segunda terminal, desde la raíz:

```powershell
mvn -pl cliente javafx:run
```
