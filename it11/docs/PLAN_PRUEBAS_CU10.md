# Plan de pruebas CU10

## Identificación

- Requisito: RF10
- Caso de uso: CU10
- Iteración: 11
- Módulo: it11
- Issue: #50
- Responsable de pruebas: Rodrigo Nieto

## Objetivo

Verificar que un paciente puede consultar sus pruebas
de seguimiento y revisiones periódicas, mostrando
su periodicidad y próxima fecha prevista, sin acceder
a los seguimientos de otros pacientes.

## Casos de prueba

| ID | Técnica | Escenario | Resultado esperado |
|---|---|---|---|
| CU10-P01 | Equivalencia | Paciente con un seguimiento de dos revisiones propias | Se muestran las dos revisiones asociadas al paciente correcto |
| CU10-P02 | Equivalencia | Consulta de seguimientos de otro paciente | No se muestran datos ajenos |
| CU10-P03 | Equivalencia | Seguimiento con periodicidad definida | Se muestra la periodicidad registrada |
| CU10-P04 | Equivalencia | Seguimiento con próxima fecha definida | Se muestra la fecha prevista |
| CU10-P05 | Valores límite | Seguimiento con una sola revisión | Comportamiento pendiente de confirmar en el diseño |
| CU10-P06 | Conjetura de errores | Intento de consultar información usando una identidad ajena | No debe permitir acceder a los datos del otro paciente |

## Aspectos pendientes de diseño

- Confirmar cómo se relaciona el usuario SSO con el DNI.
- Determinar cómo se almacenan los seguimientos.
- Concretar los límites admitidos para las revisiones.
- Justificar la combinación de pruebas (each use o pairwise).
- Implementar las pruebas con JUnit.
- Registrar sus resultados en la Wiki.


## Técnicas de diseño de pruebas

### 1. Clases de equivalencia

Se identifican los siguientes escenarios:

- Paciente con seguimientos registrados.
- Paciente sin seguimientos registrados.
- Paciente que intenta consultar seguimientos ajenos.

Se comprobará que la consulta muestra únicamente
los seguimientos correspondientes al paciente autenticado.

### 2. Análisis de valores límite

Se estudiarán seguimientos con:

- 0 revisiones.
- 1 revisión.
- 2 revisiones.

El caso de dos revisiones corresponde al plan CU10-P01.

El comportamiento esperado para 0 y 1 revisiones
deberá concretarse en el diseño de la iteración.

### 3. Conjetura de errores

Se comprobarán posibles errores de seguridad:

- Intentar consultar seguimientos de otro paciente.
- Utilizar una identidad no autenticada.
- Intentar acceder a un seguimiento que no pertenece
  al paciente autenticado.

### 4. Combinación de pruebas

Se propone utilizar la estrategia Each Use,
cubriendo al menos una vez cada clase de equivalencia,
los valores límite acordados y los errores identificados.

La selección definitiva se revisará cuando estén
definidas las clases y operaciones de CU10.

### 5. Trazabilidad

Requisito: RF10
Caso de uso: CU10
Criterio: CA-01
Plan oficial: CU10-P01
Issue: #50
Iteración: 11