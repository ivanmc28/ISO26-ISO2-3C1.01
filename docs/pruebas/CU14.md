# Diseño de pruebas · CU14 – Consultar las agendas de realización disponibles

**Requisito:** RF14 · **Iteración:** 8 · **Módulo:** `agendas` · **Issue:** #37

## Comportamiento esperado

El médico (o el personal administrativo) consulta los huecos libres de un médico en una fecha. `ConsultaAgendasImpl.consultarDisponibles` cruza dos fuentes: la jornada definida en CU26 (`ServicioJornadas`) y los huecos libres (`HuecosLibres`). Devuelve solo los huecos que caen por completo dentro de la jornada, ordenados por hora de inicio. Si el médico no tiene jornada ese día, devuelve una lista vacía. Los pacientes y el solicitante nulo no tienen acceso.

Los huecos libres se simulan con `HuecosLibresSimulado`, porque los reales los generan otros casos de uso (CU23 a CU25, CU29). Este caso de uso aún no tiene servidor HTTP ni pantalla.

## Pruebas en `ConsultaAgendasImpl`

Fichero: `agendas/src/test/java/es/uclm/esi/iso2/agendas/consulta/ConsultaAgendasImplTest.java`. Jornada de partida: médico `m1`, 01/12/2026, de 09:00 a 14:00.

| ID | Regla | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|
| CP14-01 | Huecos dentro de la jornada, ordenados | Huecos 12:00–13:00 y 09:00–10:00, añadidos en ese orden; consulta de un médico | Salen los dos, primero el de 09:00 | Clases de equivalencia |
| CP14-02 | Se excluyen los huecos fuera de la jornada | Huecos 08:00–10:00 (empieza antes), 13:00–15:00 (acaba después) y 10:00–11:00 (dentro) | Solo el de 10:00–11:00 | Valores límite |
| CP14-03 | Se incluyen los huecos que tocan los límites | Un hueco 09:00–14:00, igual a la jornada | Se devuelve (1 resultado) | Valores límite |
| CP14-04 | Día sin jornada | Hueco libre el 01/12, consulta del 02/12 | Lista vacía | Clases de equivalencia |
| CP14-05 | Solo médicos y administrativos | Paciente y solicitante nulo | `AccesoDenegadoException` | Clases de equivalencia |
| CP14-06 | Argumentos válidos | Id de médico en blanco o nulo; fecha nula | `IllegalArgumentException` | Conjetura de errores |
| CP14-07 | Dependencias obligatorias | Constructor con jornadas nulas o con huecos nulos | `NullPointerException` | Conjetura de errores |

## Pruebas en `HuecosLibresSimulado`

Fichero: `agendas/src/test/java/es/uclm/esi/iso2/agendas/consulta/HuecosLibresSimuladoTest.java`.

| ID | Regla | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|
| CP14-08 | Filtra por médico y fecha | Huecos de `m1` el 01/12, de `m2` el 01/12 y de `m1` el 02/12; consulta de `m1` el 01/12 y de un médico sin huecos | Solo el hueco de `m1` ese día; para el médico sin huecos, lista vacía | Clases de equivalencia |
| CP14-09 | No admite huecos nulos | Añadir un hueco nulo | `NullPointerException` | Conjetura de errores |

**Ejecución:** `mvn -B -pl agendas -am verify` desde la raíz. Cobertura mínima de líneas por módulo: 75 %.