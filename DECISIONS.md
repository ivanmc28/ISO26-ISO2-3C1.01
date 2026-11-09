# Decisiones del proyecto

## D-001 · Crear el proyecto en Maven

**Fecha:** 19/10 · It. 0 · Acta: 19/10

**Contexto:** Hay que crear el proyecto base del sistema, con aplicación servidor y aplicación cliente.

**Decisión:** Se decide crear el proyecto en Maven siguiendo las instrucciones del PDF, utilizando `pom.xml` y la estructura cliente-servidor.

## D-002 · Estructura Maven multimódulo

**Fecha:** 19/10 · It. 0 · Acta: 19/10 · Issue: #12

**Contexto:** Hay dos aplicaciones, servidor y cliente, en un mismo repositorio.

**Decisión:** `pom` padre `radiodiagnostico` con dos módulos: `servidor` y `cliente`.

**Alternativas:** Dos repositorios; un solo módulo.

**Motivo:** Un `mvn verify` construye todo y las versiones se fijan una vez en el padre.

**Consecuencias:** Cada módulo con su versión; al cambiar la del padre, actualizar `<parent>`.

## D-003 · ¿Una viñeta de «consulta y gestión» es un requisito o son dos?

**Fecha:** 26/10 · It. 0 · Acta: 26/10

**Contexto:** El enunciado tiene varias funcionalidades que agrupan varias acciones (consultar y gestionar). Debemos indicar si estas acciones se van a representar como un único requisito funcional o como varios.

**Decisión:** Vamos a considerar un requisito funcional independiente para cada funcionalidad del usuario, por lo tanto, separamos consulta y gestión.

**Alternativas:** Mantenerlos como un único requisito funcional, aunque agrupe varias acciones.

**Motivo:** Facilitar la identificación de los casos de uso y aplicar la relación 1:1 entre requisitos funcionales y casos de uso.

**Consecuencias:** Los requisitos funcionales se identificarán individualmente. A cada requisito funcional se le asociará un caso de uso y una iteración.

## D-004 · Varios casos de uso por iteración

**Fecha:** 09/11 · It. 0 · Acta: pendiente

**Contexto:** D-003 fija 1 RF = 1 CU. El enunciado recomienda además 1 CU = 1 iteración, pero no lo exige. Con 41 casos de uso, seguir ese 1:1 daría 41 iteraciones, y la práctica se entrega el 15/12.

**Decisión:** Se mantiene 1 RF = 1 CU, pero cada iteración agrupa entre 2 y 4 casos de uso relacionados (mismo actor o misma funcionalidad).

**Alternativas:** 1 CU por iteración.

**Motivo:** La planificación actual cubre los 41 CU en 13 iteraciones de desarrollo, con horas y costes calculados. 41 iteraciones no caben en el plazo.

**Consecuencias:** Cada iteración genera varios CU. Se crea un issue por CU dentro de la iteración, y la estimación RADIT se hace por iteración. Hay que actualizar la consecuencia de D-003 y revisar las fechas de la planificación.

## D-005 · Un módulo Maven por iteración

**Fecha:** 09/11 · It. 0 · Acta: pendiente

**Contexto:** D-002 definió dos módulos (`servidor` y `cliente`), pero el enunciado pide que cada iteración genere un componente, es decir, un módulo Maven.

**Decisión:** Cada iteración genera su propio módulo Maven bajo el `pom` padre `radiodiagnostico`. D-002 queda sustituida en lo referente al número de módulos; se mantiene el `pom` padre y el `mvn verify` único.

**Alternativas:** Mantener solo `servidor` y `cliente` y justificarlo ante el profesor.

**Motivo:** Es lo que pide el enunciado, y permite versionar y entregar cada componente de forma independiente con SemVer.

**Consecuencias:** Hay que reestructurar los `pom.xml` y fijar el reparto exacto de módulos y sus versiones en el plan de gestión de configuración (pendiente).