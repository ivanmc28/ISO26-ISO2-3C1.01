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

## D-006 · Replanificación de las iteraciones

**Fecha:** 09/11 · It. 0 · Acta: 09/11

**Contexto:** La planificación inicial situaba las iteraciones 1 a 13 entre el 02/11 y el 18/11 y la iteración 14 entre el 19/11 y el 20/11. A fecha 09/11 solo se ha completado la iteración 0 (estructura Maven, plantilla de issues, decisiones y plan de configuración), por lo que esas fechas ya no son alcanzables.

**Decisión:** Se mantiene la agrupación de casos de uso por iteración (D-004) y se desplazan las fechas: iteraciones 1 a 13 entre el 16/11 y el 11/12, e iteración 14 (integración, despliegue y manual) hasta el 14/12. La entrega de la práctica es el 15/12.

**Alternativas:** Mantener las fechas originales y documentar la desviación; reducir el alcance eliminando casos de uso de baja prioridad.

**Motivo:** Las fechas originales exigían terminar una iteración por día con todo el equipo a tiempo completo, algo no realista junto al resto de la carga del cuatrimestre. Replanificar permite un seguimiento coherente con los issues y el tablero.

**Consecuencias:** Se actualizan la página Planificación de la wiki y el calendario de versiones del plan de gestión de configuración. La desviación y sus causas se analizan en el documento de teoría. Las iteraciones 1 a 4 (servidor y administración) pasan a ser las primeras de la nueva agenda.

## D-007 · Características de calidad prioritarias (ISO 25010)

**Fecha:** 09/11 · It. 0 · Acta: 09/11

**Contexto:** El sistema gestiona datos clínicos de pacientes y debe integrarse con SSO, HCE, admisión y RIS/PACS mediante estándares sanitarios (DICOM, HL7, FHIR).

**Decisión:** Se priorizan seis de las ocho características de ISO 25010: seguridad, compatibilidad (interoperabilidad), adecuación funcional, mantenibilidad, usabilidad y fiabilidad. Eficiencia de desempeño y portabilidad se consideran secundarias.

**Alternativas:** Aplicar las ocho características con el mismo peso.

**Motivo:** El riesgo principal es la exposición de datos clínicos y el fallo de las integraciones; la mantenibilidad es clave en un desarrollo iterativo con agentes de IA y la usabilidad condiciona a pacientes y personal no técnico.

**Consecuencias:** El plan de gestión de calidad define métricas y actividades de control para esas seis características. Se derivan requisitos no funcionales adicionales a los R1 a R6 actuales.


## D-008 · Reparto de los casos de uso entre el equipo

**Fecha:** 12/11 · It. 0 · Acta: pendiente

**Contexto:** Hay 41 casos de uso agrupados en 13 iteraciones de desarrollo (D-004). Hay que asignar cada uno a una persona mediante un issue (#9).

**Decisión:** Se reparten los 41 casos de uso entre las 6 personas del equipo: 7 cada una, salvo el coordinador, que lleva 6 porque se ocupa de las entregas y de los merges a `main`. Cada iteración tiene un responsable de módulo; las iteraciones 8 y 9 se reparten entre dos personas. El detalle está en `docs/reparto-casos-de-uso.md`.

**Alternativas:** Repartir por rol; repartir iteraciones enteras, que deja cargas de 6 a 8 casos de uso.

**Motivo:** Que la carga sea pareja y que todos tengan trabajo al principio y al final del calendario, sin depender de que otro termine antes.

**Consecuencias:** Se crea un issue por caso de uso, asignado a su responsable. En las iteraciones 8 y 9, el responsable de módulo aprueba el módulo completo. El reparto puede cambiar si el equipo lo decide en acta.

## D-009 · Orden entre solicitar pruebas (CU11) y asignar citas (CU23)

**Fecha:** 12/11 · It. 0 · Acta: pendiente

**Contexto:** La planificación sitúa la asignación de citas (CU23, iteración 5) antes que la solicitud de pruebas por el médico (CU11, iteración 7), pero asignar una cita necesita una solicitud previa.

**Decisión:** No se cambia el orden de las iteraciones. En la iteración 5 las solicitudes de prueba se simulan con datos de prueba detrás de una interfaz, y se sustituyen por la implementación real en la iteración 7.

**Alternativas:** Adelantar la iteración 7 a antes de la 5.

**Motivo:** Cambiar el orden obligaría a rehacer fechas, costes y versiones ya aprobados en D-006.

**Consecuencias:** La iteración 5 define la interfaz de solicitudes y la iteración 7 la implementa. Hay que revisar las pruebas de la iteración 5 al llegar a la 7.
