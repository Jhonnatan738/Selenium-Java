<h1 align="center"> Selenium & Java Automation Suite</h1>

<p align="center">
  <img src="https://img.shields.io/github/actions/workflow/status/Jhonnatan738/Selenium-java/maven.yml?style=for-the-badge" />
  <img src="https://img.shields.io/badge/java-%23ED8B00.svg?style=for-the-badge&logo=openjdk&logoColor=white" />
  <img src="https://img.shields.io/badge/-selenium-%2343B02A?style=for-the-badge&logo=selenium&logoColor=white" />
  <img src="https://img.shields.io/badge/github%20actions-%232088FF.svg?style=for-the-badge&logo=githubactions&logoColor=white" />
</p>

## Sobre el Proyecto

Este repositorio alberga un **framework de automatización robusto diseñado y construido desde cero**. A diferencia de usar soluciones pre-configuradas, este proyecto ha sido estructurado pieza a pieza, seleccionando y conectando librerías específicas para crear un ecosistema de pruebas escalable, profesional y orientado a resultados visuales, implementado con un conjunto de reglas que permiten el selfHealing de la prueba, ahorrando tiempos de mantenimiento e incrementando la confiabilidad de las pruebas.

## Tech Stack

| Herramienta | Tecnología |
| :--- | :--- |
| **Lenguaje** | ![Java](https://img.shields.io/badge/Java-ED8B00?style=flat-square&logo=openjdk&logoColor=white) v21 |
| **Automatización** | ![Selenium](https://img.shields.io/badge/Selenium-43B02A?style=flat-square&logo=selenium&logoColor=white) v4.13.0 |
| **Estrategia** | ![Cucumber](https://img.shields.io/badge/Cucumber-232121?style=flat-square&logo=cucumber&logoColor=white) BDD |
| **Gestión** | ![Maven](https://img.shields.io/badge/Maven-C71A36?style=flat-square&logo=apache-maven&logoColor=white) |
| **Pipeline** | ![GitHub Actions](https://img.shields.io/badge/GitHub_Actions-2088FF?style=flat-square&logo=github-actions&logoColor=white) |
| **Reporting** | Extent Reports (Spark), Cucumber Reports |

---

## Arquitectura del Framework (Built from Scratch)

La arquitectura sigue el patrón de diseño **Page Object Model (POM)** integrado con **BDD**, asegurando una separación clara entre la lógica de prueba y la interacción con la interfaz:

* **Núcleo de Automatización:** Construido sobre Selenium WebDriver para una manipulación precisa del DOM.
* **Motor de BDD:** Implementación completa con Cucumber (Java & TestNG), traduciendo escenarios técnicos a lenguaje de negocio (**Gherkin**).
* **Gestión Dinámica de Binarios:** Integración de `WebDriverManager` para eliminar la gestión manual de drivers y asegurar compatibilidad entre entornos.
* **Reportería Avanzada:** Sistema personalizado mediante **Extent Reports**, configurado para generar dashboards interactivos y capturas de pantalla automáticas durante todo el proceso de ejecución.

## Escenarios de Prueba (Gherkin)

- ✅ **Validación de Formulario:** Verificación de campos obligatorios y estados de error.
- ✅ **Integridad de Datos:** Validación de formatos de email y límites de caracteres.
- ✅ **Lógica de Negocio:** Verificación de cambios de fecha y cálculos dinámicos.
- ✅ **Confirmación de Envío:** Validación cruzada (*Data Comparison*) entre inputs y modales informativos.

## CI/CD & Evidencia

* **Reportes:** El framework genera dashboards detallados mediante **Extent Reports**.
* **Capturas de pantalla:** Se adjuntan automáticamente al reporte tanto en resultados exitosos como fallidos para auditoría visual.
* **Reportes Pipelines:** Los resultados se encuentran en el pipeline listos para descargar y revisar, se cargan como artefactos
* **Ubicación local:** Los resultados se encuentran en la carpeta `reports/` tras la ejecución.


## Ejecución con Docker

Funciona igual en Windows, Linux y macOS. Solo requiere Docker (en Windows y macOS, Docker Desktop ya incluye Docker Compose). No es necesario instalar Java, Maven ni Chrome.

Desde la raíz del repositorio:

```bash
docker compose run --rm pruebas
```

La primera vez construye la imagen automáticamente. Al terminar, los reportes quedan en `seleniumJava/reports/`.

Si se modifica `pom.xml`, reconstruir la imagen con:

```bash
docker compose build
```

##  Self-Healing de Localizadores (basado en reglas)

Cuando un cambio en la UI rompe un `By`, el framework intenta **repararlo en tiempo de ejecución** en lugar de fallar, lo registra en el reporte y sugiere el localizador nuevo para actualizar. Está integrado en `Waits`, así que todas las búsquedas lo usan sin cambiar las páginas ni los steps.

### Cómo funciona

1. `SelfHealingEngine.resolve()` espera el localizador original durante `primaryTimeoutSeconds`. Si existe, guarda su **huella** (tag, id, name, data-test, clases, texto, placeholder…) en `.self-healing/huellas.json` como línea base.
2. Si no hay coincidencias, aplica las reglas en orden de prioridad. Cada candidato se **valida** en la página (único, o ≥1 para listas), se **puntúa** contra la huella y se acepta el mejor si supera `minConfidence`.
3. Si ninguna regla es confiable, se devuelve el `By` original: la espera normal de `Waits` continúa y la prueba falla igual que sin self-healing. **Nunca se empeora una prueba.**

**Salvaguardas:** se rechazan candidatos ambiguos (varios elementos o dos casi igual de parecidos), los textos con números se consideran dinámicos y pesan menos, y en un empate gana el elemento más específico.

### Evidencia

* **Extent / Cucumber Reports:** cada reparación se registra como log (⚕) en el paso donde ocurrió.
* **Consola:** bloque `self-healing` al final con las sugerencias `Actualizar 'X' por 'Y'`.
* **`reports/self-healing.json`:** detalle de reparaciones, no reparados y sugerencias (incluido en los artefactos de CI).

### Configuración

`src/test/resources/selfhealing.properties` permite ajustar umbrales y habilitar/deshabilitar cada regla (`selfhealing.rule.<nombre>=false`). Cualquier clave se puede sobrescribir con `-D`:

```bash
mvn test -Dselfhealing.enabled=false            # ejecutar sin self-healing
SELF_HEALING_TIMEOUT_SECONDS=5 mvn test         # espera del localizador original antes de reparar
```

Las huellas (`.self-healing/huellas.json`) son la línea base y conviene versionarlas; `reparaciones.json` es una caché local (ignorada por git).
Para agregar una regla: implementar `HealingRule` y registrarla en `HealingRules.defaults()`.
Las pruebas del motor (`SelfHealingEngineTest`, TestNG) usan DOMs controlados y no requieren red.

## Ejecución Local

Requiere Java 21, Maven y Google Chrome.

```bash
git clone https://github.com/Jhonnatan738/Selenium-Java.git
cd Selenium-Java/seleniumJava
mvn test
```

Los resultados quedan en la carpeta `reports/`.

<p align="center">
Desarrollado por <a href="https://www.jhonnatanposada.dev/" target="_blank">Jhonnatan Posada</a>
</p>
