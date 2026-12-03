# LangChain4j Hello World — Quarkus + Ollama

![Java](https://img.shields.io/badge/Java-21-orange)
![Quarkus](https://img.shields.io/badge/Quarkus-4.0.1-blue)
![LangChain4j](https://img.shields.io/badge/Quarkus_LangChain4j-2.0.0-green)
![Ollama](https://img.shields.io/badge/Ollama-local-black)
![Maven Wrapper](https://img.shields.io/badge/Maven_Wrapper-3.3.4-%23C71A36)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

Um "hello world" de chat **sem interface gráfica**: você envia um prompt pelo **Swagger UI** ou por HTTP e recebe a resposta do modelo local **`llama3.2:1b`** via **Ollama**. O projeto usa **Java 21**, **Quarkus 4.0.1** e **Quarkus LangChain4j 2.0.0**.

> **Pré-requisito:** o **Ollama** deve estar instalado, em execução e com o modelo `llama3.2:1b` baixado. Não é necessário login nem chave de API.

---

## 1. O que o projeto faz

Um único endpoint:

```http
POST /api/chat
Content-Type: application/json
```

```json
{
  "prompt": "Explique em uma frase o que é LangChain4j."
}
```

Resposta:

```json
{
  "answer": "LangChain4j é um framework Java para integrar aplicações a modelos de linguagem.",
  "model": "llama3.2:1b"
}
```

Características:

- **Sem front-end**: a interface de teste é o Swagger UI.
- **Stateless**: cada requisição é independente; não há histórico entre chamadas.
- **LangChain4j declarativo**: o modelo é acessado por uma interface `@RegisterAiService`, sem cliente HTTP escrito à mão.
- **Validação**: o prompt é obrigatório e limitado a 8000 caracteres.
- **Erros claros**: falhas do Ollama viram respostas `400`, `429`, `502`, `503` ou `504` com código e orientação.
- **Health check**: `/q/health/ready` verifica se o daemon do Ollama está respondendo.
- **OpenAPI/Swagger**: documentação gerada automaticamente a partir do código.

---

## 2. Stack

| Tecnologia | Versão | Papel |
|---|---|---|
| Java | 21 | Linguagem e runtime |
| Quarkus | 4.0.1 | Framework da aplicação |
| Quarkus LangChain4j | 2.0.0 | Integração declarativa com o LangChain4j |
| LangChain4j | 1.24.0 | Abstração de modelos e AI Services (via BOM) |
| Quarkus REST + Jackson | 4.0.1 | Endpoint HTTP e JSON |
| SmallRye OpenAPI + Swagger UI | 4.0.1 | Documentação e interface de teste |
| SmallRye Health | 4.0.1 | Health checks |
| Hibernate Validator | 4.0.1 | Bean Validation |
| Ollama | recente | Daemon local que executa o modelo |
| Modelo padrão | `llama3.2:1b` | Modelo local configurável |
| Maven Wrapper | 3.3.4 | Build sem instalar Maven |

> As versões `4.0.1` são das **extensões Quarkus**; as bibliotecas internas são gerenciadas pelo BOM.

---

## 3. Arquitetura e fluxo

```text
Swagger UI / curl
       │ POST /api/chat {"prompt": "..."}
       ▼
ChatResource          valida o JSON e monta a resposta
       │ assistant.chat(prompt)
       ▼
ChatAssistant         AI Service (@RegisterAiService + @SystemMessage)
       │ HTTP
       ▼
Ollama local          http://localhost:11434
       │
       ▼
llama3.2:1b           inferência na máquina local
```

| Arquivo | Responsabilidade |
|---|---|
| `ChatResource` | Endpoint `POST /api/chat`, validação e resposta JSON |
| `ChatAssistant` | AI Service do LangChain4j com o *system message* |
| `ChatRequest` / `ChatResponse` | Contratos de entrada e saída |
| `ApiError` | Contrato padronizado de erro |
| `OllamaExceptionMapper` | Traduz exceções do Ollama em HTTP `400`/`429`/`502`/`503`/`504` |
| `OllamaHealthCheck` | Readiness check do daemon local |

O `ChatAssistant` é `@RequestScoped` e **não** usa `@MemoryId`. A memória é isolada e descartada a cada requisição: o endpoint é intencionalmente stateless.

---

## 4. Pré-requisitos

### 4.1. Java 21

```bash
java -version
```

A saída deve indicar Java 21 ou superior.

### 4.2. Ollama instalado e em execução

1. Instale pelo site oficial: <https://ollama.com/download>.
2. Verifique:

   ```bash
   ollama --version
   ```

3. Garanta que o daemon está rodando. No Windows, o aplicativo do Ollama normalmente já inicia em segundo plano. Se necessário:

   ```bash
   ollama serve
   ```

4. Confirme que a API local responde:

   ```bash
   curl http://localhost:11434/api/tags
   ```

> Sem o Ollama em execução, o endpoint de chat retorna `503` e o readiness fica `DOWN`.

### 4.3. Modelo `llama3.2:1b`

Baixe o modelo (cerca de 1,3 GB):

```bash
ollama pull llama3.2:1b
```

Teste antes de subir a aplicação:

```bash
ollama run llama3.2:1b "Responda apenas: ok"
```

Confira o modelo na lista local:

```bash
ollama ls
```

> `llama3.2:1b` é um modelo local da Meta com ~1,2 bilhão de parâmetros. Se o Ollama não reconhecer o modelo, atualize-o para a versão mais recente.

---

## 5. Como executar

### 5.1. Modo de desenvolvimento (recomendado)

Windows (PowerShell):

```powershell
.\mvnw.cmd quarkus:dev
```

Linux/macOS:

```bash
chmod +x mvnw
./mvnw quarkus:dev
```

A aplicação sobe em <http://localhost:8080> com *live reload*. Para parar, pressione `Ctrl+C`.

> Por padrão, o bind é `127.0.0.1` (somente loopback). Para expor na rede, defina `QUARKUS_HTTP_HOST=0.0.0.0` conscientemente e proteja o endpoint; ele não tem autenticação.

### 5.2. Jar de produção

Windows:

```powershell
.\mvnw.cmd clean package
java -jar target\quarkus-app\quarkus-run.jar
```

Linux/macOS:

```bash
./mvnw clean package
java -jar target/quarkus-app/quarkus-run.jar
```

O `package` executa os testes automatizados. Eles **não precisam do Ollama** (o AI Service é mockado).

### 5.3. Trocar o modelo no build

```powershell
$env:OLLAMA_CHAT_MODEL = "llama3.2:1b"
.\mvnw.cmd clean package
java -jar target\quarkus-app\quarkus-run.jar
```

> **Importante:** `OLLAMA_CHAT_MODEL` é uma propriedade **build-time fixed** da extensão Quarkus LangChain4j. No `quarkus:dev` ela funciona porque o dev mode recompila. No jar de produção, o valor é gravado durante o `package`; definir a variável apenas no `java -jar` **não** troca o modelo.
>
> `OLLAMA_BASE_URL`, `OLLAMA_TIMEOUT`, `QUARKUS_HTTP_HOST` e `QUARKUS_HTTP_PORT` são lidos em runtime.

---

## 6. Como usar a API

### 6.1. Swagger UI

Com a aplicação rodando, acesse:

```text
http://localhost:8080/q/swagger-ui/
```

1. Expanda **Chat**.
2. Clique em **POST /api/chat** e depois em **Try it out**.
3. Use o corpo:

   ```json
   {
     "prompt": "Explique em uma frase o que é LangChain4j."
   }
   ```

4. Clique em **Execute**.

Especificação OpenAPI:

- JSON: <http://localhost:8080/q/openapi?format=json>
- YAML: <http://localhost:8080/q/openapi>

### 6.2. Chamando por HTTP

Windows (PowerShell):

```powershell
$body = [System.Text.Encoding]::UTF8.GetBytes(
  '{"prompt":"Explique em uma frase o que é LangChain4j."}'
)
Invoke-RestMethod `
  -Uri http://localhost:8080/api/chat `
  -Method Post `
  -ContentType "application/json; charset=utf-8" `
  -Body $body |
  ConvertTo-Json
```

Linux/macOS ou Git Bash:

```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{"prompt":"Explique em uma frase o que é LangChain4j."}'
```

### 6.3. Resposta de sucesso

```json
{
  "answer": "LangChain4j é um framework Java para integrar aplicações a modelos de linguagem.",
  "model": "llama3.2:1b"
}
```

### 6.4. Códigos de status

| Status | Quando acontece | Corpo |
|---|---|---|
| `200` | Resposta gerada com sucesso | `ChatResponse` |
| `400` | Corpo ausente; `prompt` ausente, vazio ou com mais de 8000 caracteres; ou requisição rejeitada pelo Ollama | Validação do Quarkus ou `{"error":"ollama_invalid_request","message":"..."}` |
| `429` | Limite de requisições do Ollama atingido | `{"error":"ollama_rate_limited","message":"..."}` |
| `502` | Sem autenticação (`401`), sem permissão (`403`), modelo inexistente (`404`) ou erro interno | `{"error":"ollama_unauthorized" \| "ollama_forbidden" \| "ollama_model_not_found" \| "ollama_error","message":"..."}` |
| `503` | Daemon do Ollama inacessível, URL inválida ou host não resolvido | `{"error":"ollama_unavailable","message":"..."}` |
| `504` | Tempo limite esgotado ao chamar o Ollama | `{"error":"ollama_timeout","message":"..."}` |
| `500` | Erro inesperado não mapeado | `{"details":"Error id ...","stack":""}` |

Exemplo com o Ollama parado:

```json
{
  "error": "ollama_unavailable",
  "message": "Não foi possível conectar ao Ollama em http://localhost:11434. Verifique o endereço (OLLAMA_BASE_URL) e se ele está instalado e em execução (ollama serve)."
}
```

---

## 7. Configuração

As configurações ficam em `src/main/resources/application.properties`.

### 7.1. Variáveis de ambiente

| Variável | Padrão | Quando aplicar | Descrição |
|---|---|---|---|
| `OLLAMA_CHAT_MODEL` | `llama3.2:1b` | build/dev | Identificador do modelo (build-time fixed) |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | runtime | URL do daemon do Ollama |
| `OLLAMA_TIMEOUT` | `120s` | runtime | Timeout das chamadas ao Ollama |
| `QUARKUS_HTTP_HOST` | `127.0.0.1` | runtime | Interface de bind |
| `QUARKUS_HTTP_PORT` | `8080` | runtime | Porta HTTP |

### 7.2. Propriedades principais

| Propriedade | Valor | Motivo |
|---|---|---|
| `quarkus.http.host` | `${QUARKUS_HTTP_HOST:127.0.0.1}` | Escuta apenas em loopback por padrão |
| `quarkus.http.port` | `8080` | Porta HTTP |
| `quarkus.langchain4j.ollama.chat-model.model-id` | `${OLLAMA_CHAT_MODEL:llama3.2:1b}` | Modelo configurável no build/dev |
| `quarkus.langchain4j.ollama.base-url` | `${OLLAMA_BASE_URL:http://localhost:11434}` | Daemon local |
| `quarkus.langchain4j.ollama.timeout` | `${OLLAMA_TIMEOUT:120s}` | Limite das chamadas |
| `quarkus.langchain4j.ollama.chat-model.temperature` | `0.2` | Respostas mais previsíveis |
| `quarkus.langchain4j.ollama.chat-model.num-predict` | `1024` | Limite de tokens gerados |
| `quarkus.langchain4j.devservices.enabled` | `false` | Impede subir container/baixar modelo automaticamente |
| `quarkus.langchain4j.ollama.devservices.enabled` | `false` | Reforça o uso do daemon local |
| `quarkus.langchain4j.ollama.log-requests` | `false` | Evita logar prompts por padrão |
| `quarkus.langchain4j.ollama.log-responses` | `false` | Evita logar respostas por padrão |
| `quarkus.swagger-ui.always-include` | `true` | Mantém o Swagger UI no jar de produção |

### 7.3. Por que os Dev Services estão desabilitados?

O Quarkus LangChain4j pode subir um container Ollama e baixar o modelo automaticamente em dev/test. Neste projeto isso é evitado porque:

- o projeto deve usar explicitamente o Ollama instalado na máquina;
- o download automático do modelo deixaria o build mais lento e pesado.

Por isso, `quarkus.langchain4j.devservices.enabled=false` e `quarkus.langchain4j.ollama.devservices.enabled=false`.

### 7.4. Usando outro modelo local

Em dev mode:

```powershell
$env:OLLAMA_CHAT_MODEL = "llama3.2:3b"
.\mvnw.cmd quarkus:dev
```

No jar de produção, defina a variável **antes** do build:

```powershell
$env:OLLAMA_CHAT_MODEL = "llama3.2:3b"
.\mvnw.cmd clean package
java -jar target\quarkus-app\quarkus-run.jar
```

Baixe o modelo antes:

```bash
ollama pull llama3.2:3b
```

> Modelos maiores exigem mais memória/CPU e podem demorar mais para responder. Ajuste `OLLAMA_TIMEOUT` se necessário.

### 7.5. Depuração de payloads

Para ver o JSON enviado e recebido, habilite temporariamente:

```properties
quarkus.langchain4j.ollama.log-requests=true
quarkus.langchain4j.ollama.log-responses=true
```

> Esses logs podem conter dados sensíveis. Mantenha desabilitados em produção.

---

## 8. Estrutura do projeto

```text
.
├── mvnw
├── mvnw.cmd
├── pom.xml
├── LICENSE
├── README.md
└── src/
    ├── main/
    │   ├── java/com/example/chat/
    │   │   ├── ApiError.java                  # contrato de erro
    │   │   ├── ChatAssistant.java             # AI Service (@RegisterAiService)
    │   │   ├── ChatRequest.java               # entrada + validação
    │   │   ├── ChatResource.java              # POST /api/chat
    │   │   ├── ChatResponse.java              # saída
    │   │   ├── OllamaExceptionMapper.java     # mapeamento de erros
    │   │   └── OllamaHealthCheck.java         # readiness do Ollama
    │   └── resources/
    │       └── application.properties
    └── test/
        ├── java/com/example/chat/
        │   ├── ChatResourceTest.java
        │   └── OllamaExceptionMapperTest.java
        └── resources/
            └── application.properties         # isola os testes do Ollama real
```

### 8.1. O AI Service

```java
@RegisterAiService
public interface ChatAssistant {

    @SystemMessage("""
            Você é o assistente do projeto LangChain4j Hello World.
            Responda sempre em português do Brasil, de forma clara, objetiva e cordial.
            Se não souber a resposta, diga que não sabe. Nunca invente fatos ou fontes.
            """)
    String chat(@UserMessage String prompt);
}
```

O Quarkus gera a implementação em tempo de build e a registra como bean CDI. Não há implementação manual nem cliente HTTP escrito no projeto.

---

## 9. Testes

```bash
./mvnw test
```

No Windows:

```powershell
.\mvnw.cmd test
```

Os testes cobrem:

- retorno `200` com a resposta do assistente (AI Service mockado);
- rejeição de corpo ausente, prompt em branco, prompt ausente e prompt com mais de 8000 caracteres (`400`);
- exposição do endpoint no documento OpenAPI;
- mapeamento de falhas do Ollama para `400`, `429`, `502`, `503` e `504`, incluindo `401`, `403`, `404`, `408`, host desconhecido e timeout.

São **18 testes** (6 de recurso + 12 de mapeamento de exceções).

Os testes **não chamam o Ollama**: usam `@InjectMock` no `ChatAssistant` e apontam `quarkus.langchain4j.ollama.base-url` para `http://localhost:11435`, porta sem servidor, garantindo isolamento total.

Para um teste real, suba o Ollama com o modelo baixado e chame o endpoint via Swagger UI ou `curl`.

---

## 10. Health checks

| Endpoint | O que verifica |
|---|---|
| `GET /q/health/live` | Se a aplicação está viva |
| `GET /q/health/ready` | Aplicação + daemon do Ollama |
| `GET /q/health` | Todos os checks |

O readiness faz `GET http://localhost:11434/api/tags` com timeout de 2 segundos. Se o daemon responder `200`, o check fica `UP`; caso contrário, `DOWN` e o endpoint retorna `503`.

Exemplo com o Ollama parado:

```json
{
  "status": "DOWN",
  "checks": [
    {
      "name": "ollama",
      "status": "DOWN",
      "data": {
        "base-url": "http://localhost:11434",
        "error": "ConnectException"
      }
    }
  ]
}
```

> O health check **não** valida se o modelo específico está baixado. Ele confirma apenas que o daemon local está acessível.

---

## 11. Segurança

- O endpoint **não possui autenticação**. Por padrão, escuta apenas em `127.0.0.1`, mas qualquer processo local pode chamá-lo.
- **Não exponha publicamente** sem adicionar autenticação/autorização e rate limiting.
- O Swagger UI fica disponível no jar de produção por `quarkus.swagger-ui.always-include=true`. Remova essa propriedade ou proteja o endpoint se não quiser expô-lo.
- O prompt é limitado a 8000 caracteres, mas isso **não** elimina prompt injection. Valide regras de negócio no código.
- Logs de request/response do Ollama ficam **desabilitados** por padrão; habilite apenas para depuração.
- A aplicação não armazena nem envia chaves de API. A inferência ocorre localmente pelo Ollama.

---

## 12. Referências oficiais

- Quarkus LangChain4j — guia do Ollama: <https://docs.quarkiverse.io/quarkus-langchain4j/dev/guide-ollama.html>
- Quarkus LangChain4j — Ollama chat model: <https://docs.quarkiverse.io/quarkus-langchain4j/dev/ollama-chat-model.html>
- Quarkus LangChain4j — AI Services: <https://docs.quarkiverse.io/quarkus-langchain4j/dev/ai-services.html>
- Quarkus LangChain4j — Messages and Memory: <https://docs.quarkiverse.io/quarkus-langchain4j/dev/messages-and-memory.html>
- Quarkus — OpenAPI/Swagger UI: <https://quarkus.io/guides/openapi-swaggerui>
- LangChain4j: <https://docs.langchain4j.dev/>
- Ollama — download: <https://ollama.com/download>
- Modelo `llama3.2:1b`: <https://ollama.com/library/llama3.2>

---

## Licença

Este projeto é distribuído sob a **licença MIT**. Você pode copiar, usar, modificar, publicar, distribuir, sublicenciar e/ou vender o software, desde que mantenha o aviso de copyright e a permissão original. Consulte o arquivo [LICENSE](LICENSE) para o texto completo.

Copyright (c) 2026 Tiago. O titular pode ser ajustado conforme o repositório.
