# Diseño de pruebas · CU40 – Integración con RIS/PACS

**Requisito:** RF40 · **Iteración:** 1 · **Módulo:** `integracion` · **Issue:** #19

## Comportamiento esperado

`RisPacsSimulado` simula el sistema de imágenes diagnósticas. Almacena imágenes de estudio (`ImagenEstudio`: prueba, modalidad y referencia) y permite recopilar las imágenes de una prueba. Pueden hacerlo los médicos y el administrador. Los pacientes y el solicitante nulo no tienen acceso. Si la prueba no tiene imágenes, el resultado es una lista vacía. Es una biblioteca simulada, sin servidor ni pantalla.

Fichero: `integracion/src/test/java/es/uclm/esi/iso2/integracion/ris/RisPacsSimuladoTest.java`. Dato de partida: la prueba `t1` tiene dos imágenes TAC.

| ID | Regla | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|
| CP40-01 | El médico recopila las imágenes | Médico que consulta `t1` | Dos imágenes | Clases de equivalencia |
| CP40-02 | El administrador también puede | Administrador que consulta `t1` | Dos imágenes | Clases de equivalencia |
| CP40-03 | Prueba sin imágenes | Médico que consulta `t9` | Lista vacía | Clases de equivalencia |
| CP40-04 | Paciente denegado | Paciente que consulta `t1` | `AccesoDenegadoException` | Clases de equivalencia |
| CP40-05 | Solicitante nulo | Solicitante nulo | `AccesoDenegadoException` | Conjetura de errores |
| CP40-06 | Identificador inválido | Id de prueba en blanco o nulo | `IllegalArgumentException` | Valores límite |
| CP40-07 | La imagen no admite nulos | Prueba, modalidad o referencia nulas, una cada vez | `NullPointerException` | Conjetura de errores |

**Ejecución:** `mvn -B -pl integracion -am verify` desde la raíz. Cobertura mínima de líneas por módulo: 75 %.