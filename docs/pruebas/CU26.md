# Diseño de pruebas · CU26 – Gestionar las agendas de los médicos por día

**Requisito:** RF26 · **Iteración:** 8 · **Módulo:** `agendas` · **Issue:** #38

## Comportamiento esperado

El personal administrativo define, consulta y elimina la jornada de un médico en un día concreto (`Jornada`: médico, fecha, hora de inicio y hora de fin). Solo hay una jornada por médico y día: definir otra la sustituye. Los médicos pueden consultar las jornadas, pero no gestionarlas. Los pacientes y el solicitante nulo no tienen acceso. `JornadasEnMemoria` guarda las jornadas en memoria, sin persistencia.

**Pendiente (D-020):** rechazar los cambios de jornada que dejen citas activas fuera del horario, o que eliminen una jornada con citas. Todavía no está implementado, porque `agendas` no tiene un contrato para consultar las citas. No lo cubren las pruebas de abajo.

## Pruebas en `JornadasEnMemoria`

Fichero: `agendas/src/test/java/es/uclm/esi/iso2/agendas/jornadas/JornadasEnMemoriaTest.java`. Jornada de partida: médico `m1`, 01/12/2026, de 09:00 a 14:00, definida por un administrativo.

| ID | Regla | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|
| CP26-01 | Definir y consultar | Consultar la jornada de `m1` el 01/12 | Se devuelve la misma jornada | Clases de equivalencia |
| CP26-02 | Definir reemplaza la existente | Definir para `m1` y el mismo día una jornada de 15:00 a 20:00 | La consulta devuelve la nueva | Clases de equivalencia |
| CP26-03 | El médico consulta pero no gestiona | Médico que consulta, define y elimina | La consulta funciona; definir y eliminar lanzan `AccesoDenegadoException` | Clases de equivalencia |
| CP26-04 | Paciente y nulo denegados | Paciente y solicitante nulo que consultan; médico que pide `jornadasDelDia` | `AccesoDenegadoException` | Clases de equivalencia |
| CP26-05 | Consultar sin jornada | Consultar el médico `m2`, que no tiene jornada | Resultado vacío | Clases de equivalencia |
| CP26-06 | Eliminar devuelve si existía | Eliminar la jornada de `m1` dos veces seguidas | La primera devuelve `true` y deja la consulta vacía; la segunda devuelve `false` | Clases de equivalencia |
| CP26-07 | Jornada nula | Definir una jornada nula | `IllegalArgumentException` | Conjetura de errores |
| CP26-08 | Argumentos válidos | Id de médico en blanco o nulo y fecha nula al consultar; id en blanco al eliminar; fecha nula en `jornadasDelDia` | `IllegalArgumentException` | Conjetura de errores |
| CP26-09 | Jornadas del día ordenadas y filtradas | Jornadas de `m1` (09:00), `m2` (08:00) y `m3` (09:00) el 01/12 y de `m4` el 02/12 | Salen `m2`, `m1`, `m3`, ordenadas por hora de inicio; `m4` no sale | Clases de equivalencia |

## Pruebas en `Jornada`

Fichero: `agendas/src/test/java/es/uclm/esi/iso2/agendas/jornadas/JornadaTest.java`.

| ID | Regla | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|
| CP26-10 | Jornada válida | Médico, fecha y horas 09:00 a 14:00 | Se crea y conserva el id del médico | Clases de equivalencia |
| CP26-11 | El inicio debe ser anterior al fin | Inicio posterior al fin e inicio igual al fin | `IllegalArgumentException` | Valores límite |
| CP26-12 | No admite nulos | Médico, fecha, inicio o fin nulos, uno cada vez | `NullPointerException` | Conjetura de errores |

**Ejecución:** `mvn -B -pl agendas -am verify` desde la raíz. Cobertura mínima de líneas por módulo: 75 %.