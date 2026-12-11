# Diseño de pruebas · CU39 – Integración con admisión de pacientes

**Requisito:** RF39 · **Iteración:** 1 · **Módulo:** `integracion` · **Issue:** #18

## Comportamiento esperado

`AdmisionSimulada` simula el sistema de admisión. Registra pacientes (`DatosPaciente`: id, nombre y DNI) y permite buscarlos por identificador. Pueden registrar y buscar el personal administrativo y el administrador. Los médicos y el solicitante nulo no tienen acceso. Si el paciente no existe, la búsqueda devuelve un resultado vacío. Es una biblioteca simulada, sin servidor ni pantalla. CU27 la usa para comprobar que el paciente está registrado.

Fichero: `integracion/src/test/java/es/uclm/esi/iso2/integracion/admision/AdmisionSimuladaTest.java`. Dato de partida: el paciente `p1` (Ana) registrado por un administrativo.

| ID | Regla | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|
| CP39-01 | El administrativo busca un paciente existente | Administrativo que busca `p1` | Se devuelven los datos de Ana | Clases de equivalencia |
| CP39-02 | El administrador también puede | Administrador que busca `p1` | El resultado está presente | Clases de equivalencia |
| CP39-03 | Paciente inexistente | Buscar el id `zz` | Resultado vacío | Clases de equivalencia |
| CP39-04 | El médico no tiene permiso | Médico que busca y que registra | `AccesoDenegadoException` en ambos casos | Clases de equivalencia |
| CP39-05 | Solicitante nulo | Solicitante nulo que busca | `AccesoDenegadoException` | Conjetura de errores |
| CP39-06 | Identificador inválido | Id en blanco o nulo | `IllegalArgumentException` | Valores límite |
| CP39-07 | Registrar un paciente nulo | Registrar `null` | `IllegalArgumentException` | Conjetura de errores |
| CP39-08 | Los datos no admiten nulos | Id, nombre o DNI nulos, uno cada vez | `NullPointerException` | Conjetura de errores |

**Ejecución:** `mvn -B -pl integracion -am verify` desde la raíz. Cobertura mínima de líneas por módulo: 75 %.