# Diseño de pruebas · CU38 – Integración con la HCE

**Requisito:** RF38 · **Iteración:** 1 · **Módulo:** `integracion` · **Issue:** #17

## Comportamiento esperado

`HceSimulada` simula la historia clínica electrónica. Guarda entradas de historial (`EntradaHistorial`: paciente, fecha y descripción) y permite consultar el historial de un paciente. Pueden consultarlo los médicos y el propio paciente, pero un paciente no puede ver el de otro. Los administrativos y el solicitante nulo no tienen acceso. Es una biblioteca simulada, sin servidor ni pantalla.

Fichero: `integracion/src/test/java/es/uclm/esi/iso2/integracion/hce/HceSimuladaTest.java`. Dato de partida: el paciente `p1` tiene una entrada («Rx tórax», 10/01/2026).

| ID | Regla | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|
| CP38-01 | El médico ve el historial | Médico que consulta a `p1` | Una entrada | Clases de equivalencia |
| CP38-02 | El paciente ve el suyo | `p1` que consulta su historial | Se devuelve la entrada «Rx tórax» | Clases de equivalencia |
| CP38-03 | El paciente no ve el de otro | `p2` que consulta a `p1` | `AccesoDenegadoException` | Clases de equivalencia |
| CP38-04 | Administrativo denegado | Administrativo que consulta a `p1` | `AccesoDenegadoException` | Clases de equivalencia |
| CP38-05 | Solicitante nulo | Solicitante nulo | `AccesoDenegadoException` | Conjetura de errores |
| CP38-06 | Identificador inválido | Id de paciente en blanco o nulo | `IllegalArgumentException` | Valores límite |
| CP38-07 | Paciente sin entradas | Médico que consulta a `p9`, sin historial | Lista vacía | Clases de equivalencia |
| CP38-08 | La entrada no admite nulos | Paciente, fecha o descripción nulos, uno cada vez | `NullPointerException` | Conjetura de errores |

**Ejecución:** `mvn -B -pl integracion -am verify` desde la raíz. Cobertura mínima de líneas por módulo: 75 %.