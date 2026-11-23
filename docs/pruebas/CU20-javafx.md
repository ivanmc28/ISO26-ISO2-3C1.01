# Pruebas del cliente JavaFX del CU20

Contrato HTTP: `POST /pacientes`, cuerpo `application/x-www-form-urlencoded` en UTF-8 y respuesta `text/plain; charset=utf-8`. Códigos 201 para alta correcta, 400 para datos inválidos y 409 para DNI duplicado.

| Escenario | Entradas | Resultado esperado | Técnica |
|---|---|---|---|
| Alta desde el cliente | José, Gómez y campos con espacios, tildes, & y + | El servidor recibe los cinco valores completos en UTF-8 | Clases de equivalencia |
| Respuestas del servidor | 201, 400, 409 | El cliente conserva el código y el mensaje | Each use |
| Respuesta inesperada | 500 | Mensaje de error del servidor | Conjetura de errores |
| Servidor inaccesible | Puerto local sin servicio | Excepción de conexión, recuperable por la ventana | Conjetura de errores |
| Envío desde la ventana | Cinco campos rellenos | Se envían sus valores y se muestra la respuesta | Clases de equivalencia |
| Petición en curso | Respuesta pendiente | Botón desactivado y ventana disponible | Conjetura de errores |
| Error de conexión desde la ventana | Fallo al enviar | Mensaje de conexión y botón disponible para reintentar | Conjetura de errores |

Las pruebas de las reglas de alta y conservación de la ficha original siguen en `AltaPacienteTest` y `ServidorAdmisionTest`. Las pruebas de ventana se ejecutan con Monocle en modo sin pantalla.

## Comprobación manual

Desde la raíz, ejecutar `mvn package`. En una terminal, arrancar el servidor con `java -cp servidor/target/servidor-1.0.0-SNAPSHOT.jar pacientes.web.ServidorAdmision`. En otra terminal, abrir el cliente con `mvn -pl cliente javafx:run`.

Enviar José Gómez, DNI `12345678Z`, edad `32` y teléfono `600000000`. Debe aparecer la confirmación del alta. Repetir el DNI con otro nombre debe mostrar el error de duplicado. Dejar un campo vacío o introducir una edad no entera debe mostrar el error de validación del servidor. Detener el servidor y enviar otro alta debe mostrar un mensaje de conexión y permitir reintentar.

## Ejecución automatizada del 23/11/2026

Rama `feature/CU20-javafx`, cambios pendientes de commit. `mvn verify` ejecuta 58 pruebas: 10 en cliente, 19 en servidor y 29 en integración. Cero fallos, errores y pruebas omitidas. La cobertura de líneas medida es 72/76 (94,7 %) en cliente y 88/98 (89,8 %) en servidor. La comprobación manual de la ventana conectada queda pendiente.
