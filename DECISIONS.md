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