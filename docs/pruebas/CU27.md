# Diseño de pruebas · CU27 – Gestionar las listas de espera

**Requisito:** RF27 · **Iteración:** 8 · **Módulo:** `agendas` · **Issue:** #39

## Comportamiento esperado

El personal administrativo añade, lista y retira entradas de la lista de espera (`EntradaEspera`: paciente, tipo de prueba, prioridad y fecha). Las prioridades son `URGENTE`, `PREFERENTE` y `ORDINARIO`. La lista se ordena por prioridad y, a igual prioridad, por fecha (la más antigua primero). El paciente debe estar registrado en Admisión (`AdmisionSimulada`). No puede haber dos entradas del mismo paciente para la misma prueba. Solo los administrativos tienen acceso. `retirarAlConfirmar` retira la entrada solo si la acción de asignar la cita termina bien.

## Pruebas en `ListaEsperaEnMemoria`

Fichero: `agendas/src/test/java/es/uclm/esi/iso2/agendas/listaespera/ListaEsperaEnMemoriaTest.java`. Pacientes registrados en Admisión: `p1` a `p4`. Prueba: `t1`.

| ID | Regla | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|
| CP27-01 | Añadir y listar | Añadir una entrada de `p1` | La lista tiene una entrada | Clases de equivalencia |
| CP27-02 | Orden por prioridad y antigüedad | `p1` ordinario (día 1), `p2` urgente (día 5), `p3` preferente (día 2), `p4` urgente (día 3) | Orden `p4`, `p2`, `p3`, `p1` | Clases de equivalencia |
| CP27-03 | Paciente no registrado | Entrada de un paciente que no está en Admisión | `IllegalArgumentException` | Clases de equivalencia |
| CP27-04 | Duplicado rechazado | Dos entradas de `p1` para la misma prueba | La segunda lanza `IllegalStateException` | Clases de equivalencia |
| CP27-05 | Mismo paciente en otra prueba | `p1` en `t1` y en `t2` | Se admiten las dos (2 entradas) | Clases de equivalencia |
| CP27-06 | Retirar devuelve si existía | Retirar `p1` y `t1` dos veces | La primera devuelve `true` y la segunda `false`; la lista queda vacía | Clases de equivalencia |
| CP27-07 | Entrada nula | Añadir una entrada nula | `IllegalArgumentException` | Conjetura de errores |
| CP27-08 | Identificadores inválidos | Retirar con paciente o prueba en blanco o nulos | `IllegalArgumentException` | Conjetura de errores |
| CP27-09 | Solo administrativos | Médico que añade, retira y lista; solicitante nulo que lista | `AccesoDenegadoException` | Clases de equivalencia |
| CP27-10 | Dependencia obligatoria | Constructor con la admisión nula | `NullPointerException` | Conjetura de errores |
| CP27-11 | La entrada sigue hasta confirmar | `retirarAlConfirmar` con una acción que falla, con una que termina bien y sobre una entrada que ya no existe | Si la acción falla (`IllegalStateException`), la entrada sigue en la lista; si termina bien, devuelve su resultado y la entrada se retira; sin entrada, no se ejecuta la acción y se lanza `IllegalStateException` | Conjetura de errores |

## Pruebas en `EntradaEspera`

Fichero: `agendas/src/test/java/es/uclm/esi/iso2/agendas/listaespera/EntradaEsperaTest.java`.

| ID | Regla | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|
| CP27-12 | Entrada válida | Paciente, prueba, prioridad `URGENTE` y fecha | Se crea y conserva la prioridad | Clases de equivalencia |
| CP27-13 | No admite nulos | Paciente, prueba, prioridad o fecha nulos, uno cada vez | `NullPointerException` | Conjetura de errores |

**Ejecución:** `mvn -B -pl agendas -am verify` desde la raíz. Cobertura mínima de líneas por módulo: 75 %.