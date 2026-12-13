# Plan de pruebas CU10

## Requisitos

RF10, iteración 11, módulo `it11`. Un paciente autenticado consulta sus seguimientos y ve la periodicidad y la próxima fecha prevista. Si carece de planes activos recibe un mensaje. Fuentes: [issue #50](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/issues/50) y [ficha CU10](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/wiki/Fichas-de-casos-de-uso#cu10).

## Análisis

CU12 conserva el plan, la primera fecha, el periodo y el total de revisiones. Su consulta `activosConProximaRevision` obtiene los planes todavía activos y su próxima revisión pendiente de generar en una sola operación. La próxima revisión es una fecha del plan prescrito. Una necesidad de cita generada ya pertenece al flujo de citación de CU23 y no cuenta como revisión pendiente de generar.

## Diseño

`GET /mis-seguimientos` resuelve el DNI con la sesión SSO y la asociación de identidad del servidor, siguiendo CU07. La ruta rechaza parámetros. Se muestran las fechas pendientes del calendario de CU12, incluidas las posteriores a la próxima. La recurrencia mantiene el anclaje en la primera fecha, incluso después de febrero. Las semanas se ven como su número equivalente de días porque `Period` ya las almacena así en CU12. [Diagramas PlantUML](../../docs/diseno/CU10.puml).

## Implementación

Se conserva el modelo de lectura `Seguimiento` del [PR #76](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/pull/76). Se amplía la periodicidad de meses a `Period` para reflejar los valores admitidos por CU12 y la lista de revisiones pasa a ser inmutable. `ConsultaSeguimientos` lee el registro de prescripciones, `ServidorSeguimientosPaciente` expone la consulta y `AplicacionSeguimientosPaciente` la muestra en JavaFX.

El servidor de demostración monta CU12 y CU10 en el puerto 8088 con el mismo registro y las sesiones `medico-demo` y `paciente-demo` para el paciente de ejemplo `12345678Z`. Iniciar `es.uclm.esi.iso2.seguimientos.ServidorSeguimientosPaciente` con `it11/target/classes`, `it07/target/classes` e `integracion/target/classes` en el classpath. Usar la pantalla médica habitual para prescribir y `mvn -pl cliente javafx:run "-Djavafx.mainClass=paciente.AplicacionSeguimientosPaciente"` para consultar. El servidor de demostración empieza sin prescripciones y comparte la generación de necesidades de CU12.

## Pruebas

Se aplica Each Use para cubrir cada clase relevante y combinar pacientes, periodicidades y revisiones pendientes.

| ID | Técnica | Escenario y criterio | Prueba automatizada |
|---|---|---|---|
| CU10-P01 | Equivalencia | Dos revisiones aparecen asociadas al paciente autenticado | `ConsultaSeguimientosTest.muestraSoloLosPlanesPropiosConSusPeriodosYFechasPrescritas` |
| CU10-P02 | Autorización | Solo se consultan los seguimientos propios, incluso con otros pacientes activos | La prueba anterior y `elPacienteVeLaPrescripcionDelMedicoEnElMismoServidor` |
| CU10-P03 | Equivalencia | Periodos en días, meses y años, con unidades combinadas | Las dos pruebas anteriores |
| CU10-P04 | Valor límite e integración | Del 31 de enero al fin de febrero y al 31 de marzo. La fecha avanza al generar una necesidad | `muestraSoloLosPlanesPropiosConSusPeriodosYFechasPrescritas` |
| CU10-P05 | Valores límite | Cero, una y dos revisiones pendientes. Un plan agotado deja de aparecer | `distingueCeroUnaYDosRevisionesPendientesYConservaInstantaneas` |
| CU10-P06 | Conjetura de errores | Token inválido, rol incorrecto, identidad sin asociación e intento de elegir DNI ajeno | `deniegaSesionesInvalidasRolesAjenosEIdentidadesSinPaciente` y la prueba HTTP |
| CU10-P07 | Integración y presentación | Prescripción por HTTP de CU12 y consulta por HTTP de CU10. La vista limpia los datos al cambiar de sesión | `elPacienteVeLaPrescripcionDelMedicoEnElMismoServidor` y `AplicacionConsultaPacienteTest` |

Verificación con `mvn -B -pl it11,cliente -am clean verify` en Java 21 y el mínimo de JaCoCo del 75 % de líneas.
