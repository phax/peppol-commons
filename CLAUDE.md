# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**peppol-commons** is a Java library collection implementing Peppol (Pan-European Public Procurement Online) e-invoicing and eDelivery standards. It provides ID handling, SMP/SML clients, SBDH processing, and related infrastructure. Licensed under Apache 2.0. Author: Philip Helger.

## Build Commands

```bash
# Full build (requires Java 17+)
mvn clean install

# Build skipping tests
mvn clean install -DskipTests

# Run tests for a single module
mvn test -pl peppol-commons

# Run a single test class
mvn test -pl peppol-commons -Dtest=PeppolTrustStoresTest

# Deploy snapshots (CI uses this on Java 17 only)
mvn -P release-snapshot deploy
```

## Module Architecture

The project has 14 Maven modules organized in layers:

**Core ID Layer:**
- `peppol-id-datatypes` — JAXB-generated classes from XSD for Peppol identifiers
- `peppol-id` — Higher-level ID data structures (ParticipantID, DocumentTypeID, ProcessID)

**Core Infrastructure:**
- `peppol-commons` — Foundation: trust stores, SML/SMP enums, certificate handling, version info
- `peppol-testfiles` — Shared test resources (UBL, SBDH, SimpleInvoicing files)

**Protocol Implementations:**
- `peppol-sbdh` — Standard Business Document Header reader/writer
- `peppol-sml-client` — SML web service client (WSDL-generated, for participant/SMP management)
- `peppol-smp-datatypes` — JAXB classes for SMP (Peppol + OASIS BDXR formats)
- `peppol-smp-client` — SMP/BDXR REST client for service discovery (Apache HttpClient5)
- `peppol-mlr` — Message Level Response builder/marshaller
- `peppol-mls` — Message Level Status builder with Schematron validation

**Directory & Extensions:**
- `peppol-directory-businesscard` — Peppol Directory business card data model (v1-v3)
- `dbnalliance-commons` — DBNAlliance security components
- `dbnalliance-xhe` — Exchange Header Envelope for DBNAlliance

The SBDH readers (`PeppolSBDHDataReader`, `HREDeliverySBDHDataReader`) and `DBNAllianceXHEDataReader` have an `extractDataStreaming (InputStream)` variant (since 13.4.0): it uses ph-xml's `ShallowXMLStreamReader` with a non-coalescing `XMLInputFactory`, runs all checks, and returns data with only the business message name (`AbstractSBDHData.setBusinessMessageName`) resp. the payload content kind (`DBNAlliancePayload.setPayloadContentKindOnly`). The `isValid*` hooks then see an empty element with the name and the attributes of the business message. phase4 relies on this for constant-memory receiving - new checks on the business message must not need its content.
- `hredelivery-commons` — Croatian eDelivery (eRacun) support

**BOM:**
- `peppol-commons-bom` — Bill of Materials with the managed versions of all artifacts; add every new module there as well

Dependencies flow downward: id-datatypes → id → commons → protocol modules.

## Code Generation

Several modules use code generation — do not edit generated files directly:
- **JAXB** (`jaxb-maven-plugin`): Generates Java from XSD schemas in `src/main/resources/external/schemas/` with bindings in `src/main/jaxb/`. Uses `ph-jaxb-plugin` for enhanced output (null-marked, equals/hashCode/toString).
- **JAX-WS** (`jaxws-maven-plugin`): Generates web service stubs in `peppol-sml-client` from WSDL, one `wsimport` execution (and target package) per WSDL in `src/main/resources/WEB-INF/wsdl/`. The BDMSL WSDL and XSD files there are copies of the DomiSML (`bdmsl-api`) originals, with the imports pointing to the local `peppol-sml-types-v1.xsd` and `peppol-identifiers-v1.xsd`. `BDMSLService-1.0` intentionally keeps the legacy `IsAlive` operation that BDMSL 5.0 moved to `BDMSLMonitoringService-1.0`, so that older SMLs keep working. Annotate every SML client API that needs a minimum BDMSL version with `@SinceBDMSL ("x.y")` (`com.helger.peppol.smlclient.support`, source retention) and state the version in its Javadoc; the Peppol SML currently runs BDMSL 5.0.4.
- Generated sources land in `target/generated-sources/`.

## Coding Conventions

- **Null safety**: Use `@NonNull` / `@Nullable` from org.jspecify
- **Immutability**: Annotate with `@Immutable` where applicable
- **Logging**: SLF4J with `private static final Logger LOGGER = LoggerFactory.getLogger(...)`
- **Test framework**: JUnit 4 (`@Test`, static assertions)
- **Test naming**: `{ClassName}Test`, test classes are `final`
- **SPI test**: every module with Java code has an `SPITest` in its root package calling `SPITestHelper.testIfAllSPIImplementationsAreValid ()` (strict)
- **Value types**: classes with `equals`/`hashCode` have a test using `TestHelper.testDefaultImplementationWith*ContentObject`
- **Package root**: `com.helger.peppol*`, `com.helger.peppolid*`, `com.helger.smpclient*`, `com.helger.dbnalliance*`
- **License header**: Apache 2.0, years 2015-2026
- **Thread-safety**: every public class except exceptions is annotated `@Immutable`, `@ThreadSafe` or `@NotThreadSafe` (`com.helger.annotation.concurrent`)
- **Log escaping**: values from a remote party (SMP responses, received SBDH/XHE data, exception messages carrying them) are wrapped in `LogEscapeHelper.getEscaped (...)` in log calls only, never in exception texts or returned values
- **forbidden-apis**: the root POM activates `forbiddenapis` with the `ph-forbidden-apis` signatures for main and test code (no `System.out`, no `String.replace` - use `StringReplace`). Class `<excludes>` there need an XML comment with the reason
- **OSGi**: All modules are OSGi bundles with explicit export packages and automatic module names

## Key Configuration

Trust stores are in `peppol-commons/src/main/resources/truststore/` (JKS, PKCS12, BCFKS formats). Default password: `"peppol"`. Supports Peppol G2 (2018) and G3 (2025) PKI infrastructure.

SMP client configuration is loaded from (in order): system property `peppol.smp.client.properties.path`, environment variable `SMP_CLIENT_CONFIG`, `application.properties`, or `smp-client.properties`.

The SMP clients create their HTTP client via `SMPHttpClientFactory` (unless a shared `HttpClientManager` is set). It installs `SMPHttpClientRetryStrategy`, which does not retry if the HTTP `Retry-After` header exceeds `SMPHttpClientSettings.getMaxRetryAfter ()`, and it disables the default retry strategy of Apache HttpClient if no retries are configured (that one waits for any `Retry-After` duration). `SMPHttpClientSettings` disables the cookie management of the HTTP client (ph-web 11.5.3+), because SMPs are stateless and a long living shared HTTP client would keep sending outdated cookies ([phoss-ap#160](https://github.com/phax/phoss-ap/issues/160)).

## CI

GitHub Actions (`.github/workflows/maven.yml`): builds on push against Java 17, 21, and 25. Snapshot deployment runs only on Java 17.
