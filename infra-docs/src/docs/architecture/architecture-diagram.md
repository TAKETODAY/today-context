# TODAY Infrastructure 架构图

> 版本: {infra-version} · 七层纵向分层架构

Web / HTTP 部分仅展示主要依赖。箭头由被依赖模块指向使用方，虚线表示可选依赖。

```mermaid
graph BT
    subgraph "Application Layer"
        APP["infra-app<br/>@InfraApplication, Bootstrap,<br/>Auto-Configuration, Health"]
        STARTERS["infra-starter-* (32 starters)<br/>Web / JDBC / Jackson / Logging / ..."]
    end

    subgraph "Web / HTTP Layer"
        WEB["infra-web<br/>Web APIs, Path Matching"]
        WEBCORE["infra-web-core<br/>Shared URI and Web Utilities"]
        WMVC["infra-webmvc<br/>DispatcherHandler, MVC Pattern"]
        WREACT["infra-http-reactive<br/>Shared Reactive HTTP Messages"]
        REACTCLIENT["infra-http-reactive-client<br/>Reactive Client Connectors"]
        REACTSERVER["infra-http-reactive-server<br/>Reactive Server Handlers,<br/>ServerHttpMessageWriter"]
        WBSOCK["infra-websocket<br/>WebSocket Client / Server"]
        HTTP["infra-http<br/>Shared HTTP Types and Transport Support"]
        CLIENTSUPPORT["infra-http-client-support<br/>Shared Client Settings and Builders"]
        HTTPCLIENT["infra-http-client<br/>Synchronous Request Factories"]
        HTTPSERVER["infra-http-server<br/>Server Request / Response, Path Models"]
        HTTPSERVICE["infra-http-service<br/>Declarative HTTP Interfaces"]
        RESTCLIENT["infra-restclient<br/>RestClient / RestTemplate"]
        WEBCLIENT["infra-webclient<br/>WebClient"]
        WCONV["infra-http-converter<br/>JSON / XML Message Converters"]
        WCODE["infra-http-codec<br/>HTTP Codecs"]
        WSERV["infra-web-server<br/>Embedded Server Lifecycle"]
        NETTY["infra-web-netty-server<br/>Netty HTTP Server"]
        REACTNETTY["infra-web-reactor-server<br/>Reactor Netty Server"]
    end

    subgraph "Data Layer"
        PERSIST["infra-persistence<br/>Lightweight ORM"]
        JDBC["infra-jdbc<br/>JDBC Abstraction"]
        TX["infra-tx<br/>Transaction Management"]
        OXM["infra-oxm<br/>Object/XML Mapping"]
        JCACHE["infra-jcache<br/>JCache (JSR-107)"]
        INTEGRATION["module/* (14 modules)<br/>Flyway / Jackson / Gson / Mail / ..."]
    end

    subgraph "Context / IoC Container"
        CTX["infra-context<br/>ApplicationContext, Events,<br/>@Conditional, Scheduling,<br/>Validation, JMX, Scripting"]
        CTXIDX["infra-context-indexer<br/>Component Indexing"]
        CTXSUP["infra-context-support<br/>Cache Support"]
    end

    subgraph "Bean Container"
        BEANS["infra-beans<br/>BeanFactory, DI,<br/>Bean Definitions,<br/>Property Accessors"]
    end

    subgraph "AOP"
        AOP["infra-aop<br/>JDK/CGLIB Proxies,<br/>Pointcuts, Interceptors,<br/>@AspectJ"]
        ASPECTS["infra-aspects<br/>AspectJ Aspects"]
    end

    subgraph "Core / Foundation"
        CORE["infra-core<br/>ASM Bytecode (Fork),<br/>Annotation Engine,<br/>Type Conversion,<br/>Environment/Properties,<br/>Resource Loading,<br/>AOT Generation,<br/>Logging, SSL, Codecs,<br/>Utilities (lang/util)"]
        EXPR["infra-expression<br/>SpEL"]
        INSTR["infra-instrument<br/>LTW Agent"]
    end

    subgraph "Build / Tooling / Testing"
        BUILD["infra-build/* (8 modules)<br/>Gradle/Maven Plugins,<br/>Annotation Processors,<br/>App Loader, Layered JAR"]
        BOM["infra-bom / infra-dependencies<br/>BOM & Dependency Mgmt"]
        TEST["infra-test / infra-test-support<br/>Test Utilities & Testcontainers"]
    end

    subgraph "JDK Support"
        JDK["JDK 17 (baseline)<br/>JDK 21 / 24 (multi-release)"]
    end

    JDK -.-> CORE
    JDK -.-> BEANS
    JDK -.-> CTX
    JDK -.-> APP

    CORE --> EXPR
    CORE --> INSTR
    CORE --> BEANS
    CORE --> AOP

    BEANS --> CTX
    AOP --> CTX

    CTX --> JDBC
    CTX --> TX
    CTX --> PERSIST
    CTX --> JCACHE
    CTX --> OXM
    CTX --> INTEGRATION

    CORE --> HTTP
    CTX --> WSERV
    HTTP --> WEBCORE
    HTTP --> CLIENTSUPPORT
    HTTP --> HTTPSERVER
    HTTP --> WREACT
    HTTP --> WCONV
    HTTPSERVER --> WEB
    HTTPSERVER --> REACTSERVER
    WEBCORE --> WEB
    WEBCORE --> RESTCLIENT
    WEBCORE --> WEBCLIENT
    WEBCORE --> REACTSERVER
    WEB --> WMVC
    WEB --> WSERV
    WEB --> WBSOCK
    WEB --> HTTPSERVICE
    WMVC --> NETTY
    WSERV --> NETTY
    WSERV --> REACTNETTY
    REACTSERVER --> REACTNETTY
    REACTSERVER -.-> WSERV
    WREACT --> REACTCLIENT
    WREACT --> REACTSERVER
    WREACT --> WCODE
    REACTCLIENT --> WEBCLIENT
    WCODE --> WEBCLIENT
    WCODE -.-> REACTSERVER
    WCONV --> RESTCLIENT
    WCONV --> WMVC
    CLIENTSUPPORT --> HTTPCLIENT
    CLIENTSUPPORT --> REACTCLIENT
    HTTPCLIENT --> RESTCLIENT
    HTTPCLIENT -.-> WBSOCK
    RESTCLIENT -.-> HTTPSERVICE
    WEBCLIENT -.-> HTTPSERVICE

    WEB -.-> APP
    INTEGRATION --> APP
    PERSIST --> APP
    TX --> APP

    APP --> STARTERS
    BUILD -.-> STARTERS
    TEST -.-> APP
    BOM -.-> STARTERS
```

---

## 层次说明

| 层次 | 核心职责 | 关键模块 |
|------|----------|----------|
| **Core / Foundation** | 字节码操作、注解引擎、类型转换、资源加载、AOT | `infra-core`, `infra-expression` |
| **Bean Container** | IoC 容器核心、依赖注入、Bean 定义 | `infra-beans` |
| **AOP** | JDK/CGLIB 代理、@AspectJ | `infra-aop`, `infra-aspects` |
| **Context / IoC** | ApplicationContext、事件、条件配置、调度、校验 | `infra-context` |
| **Data** | JDBC 抽象、事务管理、轻量 ORM、缓存 | `infra-jdbc`, `infra-tx`, `infra-persistence` |
| **Web / HTTP** | 共享 HTTP 模型、客户端实现、服务端抽象、响应式编解码与 MVC | `infra-http`, `infra-http-client-support`, `infra-http-client`, `infra-http-server`, `infra-http-reactive`, `infra-http-reactive-client`, `infra-http-reactive-server`, `infra-http-codec`, `infra-restclient`, `infra-webclient`, `infra-webmvc` |
| **Application** | 应用启动、自动配置、健康检查 | `infra-app`, `infra-starter-*` |
