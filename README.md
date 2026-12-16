<h1 align="center"> Selenium & Java Automation Suite</h1>

<p align="center">
  <img src="https://img.shields.io/github/actions/workflow/status/Jhonnatan738/Selenium-java/maven.yml?style=for-the-badge" />
  <img src="https://img.shields.io/badge/java-%23ED8B00.svg?style=for-the-badge&logo=openjdk&logoColor=white" />
  <img src="https://img.shields.io/badge/-selenium-%2343B02A?style=for-the-badge&logo=selenium&logoColor=white" />
  <img src="https://img.shields.io/badge/github%20actions-%232088FF.svg?style=for-the-badge&logo=githubactions&logoColor=white" />
</p>

## Sobre el Proyecto

Este repositorio alberga un **framework de automatización robusto diseñado y construido desde cero**. A diferencia de usar soluciones pre-configuradas, este proyecto ha sido estructurado pieza a pieza, seleccionando y conectando librerías específicas para crear un ecosistema de pruebas escalable, profesional y orientado a resultados visuales.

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

> [!IMPORTANT]
> **Pipeline de GitHub Actions:** Las pruebas se ejecutan automáticamente en cada `push` y `pull request` hacia `main`, tanto con Maven como dentro de Docker, garantizando que el código siempre sea estable.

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
