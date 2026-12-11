# Diseño de pruebas · CU37 – Integración con SSO

**Requisito:** RF37 · **Iteración:** 1 · **Módulo:** `integracion` · **Issue:** #16

## Comportamiento esperado

`SsoSimulado` simula el servicio de inicio de sesión único. Se registra un token asociado a un usuario (`UsuarioAutenticado`: id, nombre y rol) y se puede autenticar con él, comprobar si es válido o revocarlo. Un token desconocido, nulo, vacío o revocado se rechaza con `AutenticacionException`. Es una biblioteca simulada, sin servidor ni pantalla.

Fichero: `integracion/src/test/java/es/uclm/esi/iso2/integracion/sso/SsoSimuladoTest.java`. Usuario de partida: médico `m1`, con el token `tok-1` registrado.

| ID | Regla | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|
| CP37-01 | Autentica con un token válido | Autenticar y validar `tok-1` | Devuelve el médico y `esValido` es `true` | Clases de equivalencia |
| CP37-02 | Rechaza un token desconocido | Autenticar y validar `otro` | `AutenticacionException` y `esValido` es `false` | Clases de equivalencia |
| CP37-03 | Rechaza un token nulo o vacío | Token nulo y token con solo espacios | `AutenticacionException`; `esValido(null)` es `false` | Valores límite |
| CP37-04 | Un token revocado deja de valer | Revocar `tok-1` y volver a usarlo | `esValido` es `false` y autenticar lanza `AutenticacionException` | Clases de equivalencia |
| CP37-05 | Registrar con token vacío | Registrar con un token en blanco o nulo | `IllegalArgumentException` | Conjetura de errores |
| CP37-06 | El usuario no admite nulos | Crear un usuario con id nulo | `NullPointerException` | Conjetura de errores |

**Ejecución:** `mvn -B -pl integracion -am verify` desde la raíz. Cobertura mínima de líneas por módulo: 75 %.