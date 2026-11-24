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
| Reintento después de un fallo | Conexión rechazada, nueva petición válida | Segundo envío aceptado, sin perder los datos del formulario | Conjetura de errores |
| Respuestas de validación en la ventana | 400 y 409 | Mostrar el mensaje recibido y permitir corregir o reintentar | Each use |
| Solicitud sin respuesta | Tiempo de espera agotado | Excepción de tiempo de espera, ventana disponible para reintentar | Conjetura de errores |
| Validación HTTP de edad | Ausente, vacía, -1, texto, decimal, 0 | Rechazo de inválidos sin registrar; aceptación de 0 | Clases de equivalencia y valores límite |

Referencia de diseño: tema 4, `T.4_Gestion_Testing_ESPv1.15.pdf`, páginas 32–35 (clases de equivalencia, valores límite y conjetura de errores), 41–45 (selección y combinación each use), y apuntes S.04.02 v1.15. Se selecciona cada clase de entrada y sus límites, y se añaden fallos de comunicación mediante conjetura de errores. Los escenarios de validación cambian una entrada respecto al conjunto válido (each use).

Las pruebas de las reglas de alta y conservación de la ficha original siguen en `AltaPacienteTest` y `ServidorAdmisionTest`. Las pruebas de ventana se ejecutan con Monocle en modo sin pantalla.

## Comprobación manual

Desde la raíz, ejecutar `mvn package`. En una terminal PowerShell, arrancar el servidor con `java -cp "servidor/target/servidor-1.0.0-SNAPSHOT.jar;integracion/target/integracion-0.1.0-SNAPSHOT.jar" pacientes.web.ServidorAdmision`. En otra terminal, abrir el cliente con `mvn -pl cliente javafx:run`.

Enviar José Gómez, DNI `12345678Z`, edad `32` y teléfono `600000000`. Debe aparecer la confirmación del alta. Repetir el DNI con otro nombre debe mostrar el error de duplicado. Dejar un campo vacío o introducir una edad no entera debe mostrar el error de validación del servidor. Detener el servidor y enviar otro alta debe mostrar un mensaje de conexión y permitir reintentar.

## Ejecución automatizada del 23/11/2026

Commit `b8c611f`, rama `feature/CU20-javafx`. Primera ejecución de `mvn verify`, con 58 pruebas: 10 en cliente, 19 en servidor y 29 en integración. Cero fallos, errores y pruebas omitidas. La cobertura de líneas medida fue 72/76 (94,7 %) en cliente y 88/98 (89,8 %) en servidor. En esa ejecución la comprobación manual de la ventana conectada estaba pendiente.

## Ampliación y comprobación del 23/11/2026

Base `b8c611f`, ampliación de pruebas pendiente de commit en `feature/CU20-javafx`. `mvn verify` finalizado correctamente. Se mantienen las pruebas de las reglas de alta y se amplían los casos de comunicación y recuperación de errores.

| Módulo | Pruebas | Fallos | Errores | Omitidas | Líneas | Instrucciones | Ramas |
|---|---|---|---|---|---|---|---|
| cliente | 12 | 0 | 0 | 0 | 72/76 · 94,7 % | 350/361 · 97,0 % | 4/4 · 100 % |
| servidor | 33 | 0 | 0 | 0 | 93/101 · 92,1 % | 375/404 · 92,8 % | 29/32 · 90,6 % |
| integracion | 29 | 0 | 0 | 0 | 73/73 · 100 % | 388/388 · 100 % | 50/50 · 100 % |

Total de 74 pruebas. Informes locales en `<módulo>/target/surefire-reports` y `<módulo>/target/site/jacoco/index.html`. Las ramas pendientes del servidor corresponden a rutas o entradas de protocolo adicionales. El criterio del 75 % se comprueba con líneas.

Comprobación visual realizada sobre el formulario real con datos ficticios de José Gómez. Con el servidor apagado se muestra el aviso de conexión y se conserva el formulario. Tras arrancarlo, el reintento confirma el alta. Un nuevo envío del DNI muestra el duplicado. El nombre vacío muestra «El nombre es obligatorio». El procesamiento en segundo plano y el límite de espera se verifican además mediante pruebas automatizadas. Se cerraron la ventana y el servidor utilizados para estas comprobaciones.
