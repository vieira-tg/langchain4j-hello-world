# LangChain4j Hello World — Quarkus + Ollama Cloud

![Java](https://img.shields.io/badge/Java-21-orange)
![Quarkus](https://img.shields.io/badge/Quarkus-4.0.1-blue)
![LangChain4j](https://img.shields.io/badge/Quarkus_LangChain4j-2.0.0-green)
![Ollama](https://img.shields.io/badge/Ollama-Cloud-black)
![Maven Wrapper](https://img.shields.io/badge/Maven_Wrapper-3.3.4-%23C71A36)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

Um "hello world" de chat **sem interface gráfica**: você envia um prompt pelo **Swagger UI** ou por HTTP e recebe a resposta de um modelo **Ollama Cloud**. O projeto usa **Java 21**, **Quarkus 4.0.1** e a extensão **Quarkus LangChain4j 2.0.0**.

> **Pré-requisito obrigatório:** o **Ollama precisa estar instalado, em execução e autenticado** (`ollama signin`) para que o modelo cloud funcione. A aplicação conversa com o daemon local em `http://localhost:11434`, e é o daemon que encaminha a requisição para a nuvem.

---

## Índice

1. [O que o projeto faz](#1-o-que-o-projeto-faz)
2. [Stack utilizada](#2-stack-utilizada)
3. [Arquitetura e fluxo](#3-arquitetura-e-fluxo)
4. [Pré-requisitos](#4-pré-requisitos)
5. [Como executar](#5-como-executar)
6. [Como usar a API](#6-como-usar-a-api)
7. [Configuração](#7-configuração)
8. [Como o Ollama Cloud é acessado](#8-como-o-ollama-cloud-é-acessado)
9. [Estrutura do projeto](#9-estrutura-do-projeto)
10. [Testes](#10-testes)
11. [Health checks](#11-health-checks)
12. [Troubleshooting](#12-troubleshooting)
13. [Limitações e próximos passos](#13-limitações-e-próximos-passos)
14. [Segurança](#14-segurança)
15. [Referências oficiais](#15-referências-oficiais)

---

## 1. O que o projeto faz

O projeto expõe um único endpoint:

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
  "model": "gpt-oss:120b-cloud"
}
```

Características:

- **Sem tela**: não há front-end. A interface de teste é o **Swagger UI**.
- **Stateless**: cada requisição é independente; não existe histórico entre chamadas.
- **LangChain4j declarativo**: o modelo é acessado por uma interface anotada com `@RegisterAiService`, sem código de cliente HTTP escrito à mão.
- **Validação**: o prompt é obrigatório e limitado a 8000 caracteres.
- **Erros amigáveis**: falhas do Ollama viram respostas `400`, `429`, `502`, `503` ou `504` com um código e uma orientação de correção.
- **Health check**: `/q/health/ready` verifica se o daemon do Ollama está respondendo.
- **OpenAPI/Swagger**: documentação gerada automaticamente a partir do código.

---

## 2. Stack utilizada

| Tecnologia | Versão | Papel |
|---|---|---|
| Java | 21 | Linguagem e runtime |
| Quarkus | 4.0.1 | Framework da aplicação |
| Quarkus LangChain4j | 2.0.0 | Integração declarativa com o LangChain4j |
| LangChain4j | 1.24.0 | Abstração de modelos e AI Services (trazido pelo BOM) |
| Quarkus REST + Jackson (extensão Quarkus) | 4.0.1 | Endpoint HTTP e JSON |
| SmallRye OpenAPI + Swagger UI (extensão Quarkus) | 4.0.1 | Documentação e interface de teste |
| SmallRye Health (extensão Quarkus) | 4.0.1 | Health checks |
| Hibernate Validator (extensão Quarkus) | 4.0.1 | Bean Validation (`@NotBlank`, `@Size`, `@NotNull`) |
| Ollama | 0.12.0+ | Daemon local que executa/proxia modelos |
| Modelo padrão | `gpt-oss:120b-cloud` | Modelo cloud configurável |
| Maven Wrapper | 3.3.4 (Maven 3.9.16) | Build sem precisar instalar Maven |

> A versão `4.0.1` das linhas acima é a da **extensão Quarkus**. As bibliotecas internas são gerenciadas pelo BOM (por exemplo, Hibernate Validator 9.2.0, SmallRye Health 4.3.0 e SmallRye OpenAPI 4.4.1). O wrapper 3.3.4 baixa a distribuição Maven 3.9.16.

> Os modelos cloud foram introduzidos no Ollama **v0.12.0**. Use a versão mais recente disponível para evitar incompatibilidades.

---

## 3. Arquitetura e fluxo

```text
┌──────────────────┐
│ Swagger UI       │
│ /q/swagger-ui/   │
│ ou curl/Postman  │
└────────┬─────────┘
         │ POST /api/chat {"prompt": "..."}
         ▼
┌──────────────────┐
│ ChatResource     │  valida o JSON e monta a resposta
└────────┬─────────┘
         │ assistant.chat(prompt)
         ▼
┌──────────────────┐
│ ChatAssistant    │  interface @RegisterAiService
│ (AI Service)     │  + @SystemMessage
└────────┬─────────┘
         │ HTTP (REST Client)
         ▼
┌──────────────────┐
│ Ollama local     │  http://localhost:11434
│ ollama serve     │  autenticado via ollama signin
└────────┬─────────┘
         │ proxy dos modelos ":cloud"
         ▼
┌──────────────────┐
│ Ollama Cloud     │  https://ollama.com
│ gpt-oss:120b     │  cobrança por token
└──────────────────┘
```

Componentes principais:

| Arquivo | Responsabilidade |
|---|---|
| `ChatResource` | Endpoint `POST /api/chat`, validação e resposta JSON |
| `ChatAssistant` | AI Service do LangChain4j com o *system message* |
| `ChatRequest` / `ChatResponse` | Contratos de entrada e saída |
| `ApiError` | Contrato padronizado de erro |
| `OllamaExceptionMapper` | Traduz exceções do Ollama em HTTP `400`/`429`/`502`/`503`/`504` |
| `OllamaHealthCheck` | Readiness check do daemon local |

O `ChatAssistant` tem escopo padrão `@RequestScoped` e **não** usa `@MemoryId`. Por isso, a memória é isolada e descartada a cada requisição: o endpoint é intencionalmente stateless.

---

## 4. Pré-requisitos

### 4.1. Java 21

```bash
java -version
```

A saída deve indicar Java 21 (ou superior). O projeto compila com `maven.compiler.release=21`.

### 4.2. Ollama instalado e em execução

1. Instale o Ollama pelo site oficial: <https://ollama.com/download>.
2. Verifique a instalação:

   ```bash
   ollama --version
   ```

3. Garanta que o daemon está rodando. No Windows, o aplicativo do Ollama normalmente já inicia em segundo plano. Se necessário, execute:

   ```bash
   ollama serve
   ```

4. Confirme que a API local responde:

   ```bash
   curl http://localhost:11434/api/tags
   ```

> **Sem o Ollama em execução, o endpoint de chat retorna `503` e o health check de readiness fica `DOWN`.** Isso é esperado.

### 4.3. Conta Ollama, login e créditos

Modelos cloud exigem uma conta Ollama autenticada e **uso pago por token** (créditos ou plano). Não há franquia gratuita de tokens documentada oficialmente.

```bash
ollama signin
```

Para sair:

```bash
ollama signout
```

Consulte preços e limites em <https://ollama.com/pricing>.

> O cliente local **não precisa** de `OLLAMA_API_KEY`. A autenticação é feita pelo `ollama signin` e fica associada ao daemon local. `OLLAMA_API_KEY` é usada apenas para chamar `https://ollama.com/api` ou `https://ollama.com/v1` diretamente.

### 4.4. Modelo `gpt-oss:120b-cloud`

Registre o modelo localmente (recomendado):

```bash
ollama pull gpt-oss:120b-cloud
```

> Em modelos cloud, o `pull` **não baixa os pesos**. Ele apenas registra o modelo/stub localmente; a inferência acontece na nuvem. O `ollama run` também consegue registrar o stub automaticamente.

Teste o modelo antes de subir a aplicação:

```bash
ollama run gpt-oss:120b-cloud "Responda apenas: ok"
```

Verifique o modelo na lista local:

```bash
ollama ls
```

> O nome `gpt-oss:120b-cloud` é o usado pelo daemon local. A API direta em `ollama.com` usa o identificador `gpt-oss:120b`.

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

A aplicação sobe em <http://localhost:8080>. O Quarkus Dev Mode faz *live reload* automaticamente ao alterar o código.

> Por padrão, o bind é `127.0.0.1` (somente loopback). Para expor na rede, defina `QUARKUS_HTTP_HOST=0.0.0.0` conscientemente e proteja o endpoint; ele não tem autenticação.

Para parar, pressione `Ctrl+C`.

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

### 5.3. Variáveis de ambiente antes do build/dev

Windows (PowerShell):

```powershell
$env:OLLAMA_CHAT_MODEL = "gpt-oss:120b-cloud"
$env:OLLAMA_TIMEOUT = "180s"
.\mvnw.cmd quarkus:dev
```

Linux/macOS:

```bash
OLLAMA_CHAT_MODEL=gpt-oss:120b-cloud OLLAMA_TIMEOUT=180s ./mvnw quarkus:dev
```

> **Importante:** `OLLAMA_CHAT_MODEL` é uma propriedade **build-time fixed** da extensão Quarkus LangChain4j. No `quarkus:dev` ela funciona porque o dev mode recompila. No jar de produção, o valor é gravado durante o `package`; definir a variável apenas no `java -jar` **não** troca o modelo. Para trocar o modelo no jar, defina a variável antes do build:
>
> ```powershell
> $env:OLLAMA_CHAT_MODEL = "gpt-oss:120b-cloud"
> .\mvnw.cmd clean package
> java -jar target\quarkus-app\quarkus-run.jar
> ```
>
> `OLLAMA_BASE_URL`, `OLLAMA_TIMEOUT`, `QUARKUS_HTTP_HOST` e `QUARKUS_HTTP_PORT` são lidos em runtime.

---

## 6. Como usar a API

### 6.1. Swagger UI

Com a aplicação rodando, acesse:

```text
http://localhost:8080/q/swagger-ui/
```

> `/q/swagger-ui` (sem barra final) redireciona para `/q/swagger-ui/`.

Na tela:

1. Expanda **Chat**.
2. Clique em **POST /api/chat**.
3. Clique em **Try it out**.
4. Substitua o exemplo por:

   ```json
   {
     "prompt": "Explique em uma frase o que é LangChain4j."
   }
   ```

5. Clique em **Execute**.

A especificação OpenAPI fica em:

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
  "model": "gpt-oss:120b-cloud"
}
```

### 6.4. Códigos de status

| Status | Quando acontece | Corpo |
|---|---|---|
| `200` | Resposta gerada com sucesso | `ChatResponse` |
| `400` | Corpo ausente; `prompt` ausente, vazio ou com mais de 8000 caracteres; ou requisição rejeitada pelo Ollama | Validação do Quarkus ou `{"error":"ollama_invalid_request","message":"..."}` |
| `429` | Limite de requisições/concorrência do Ollama Cloud atingido | `{"error":"ollama_rate_limited","message":"..."}` |
| `502` | Ollama sem autenticação (`401`), sem permissão/acesso (`403`), modelo inexistente (`404`) ou erro interno da nuvem | `{"error":"ollama_unauthorized" \| "ollama_forbidden" \| "ollama_model_not_found" \| "ollama_error","message":"..."}` |
| `503` | Daemon do Ollama inacessível, URL inválida ou host não resolvido | `{"error":"ollama_unavailable","message":"..."}` |
| `504` | Tempo limite esgotado ao chamar o Ollama | `{"error":"ollama_timeout","message":"..."}` |
| `500` | Erro inesperado não mapeado | `{"details":"Error id ...","stack":""}` |

Exemplo de erro quando o Ollama está parado:

```json
{
  "error": "ollama_unavailable",
  "message": "Não foi possível conectar ao Ollama em http://localhost:11434. Verifique o endereço (OLLAMA_BASE_URL) e se ele está instalado e em execução (ollama serve)."
}
```

---

## 7. Configuração

As configurações ficam em `src/main/resources/application.properties`.

### 7.1. Variáveis de ambiente suportadas

| Variável | Padrão | Quando aplicar | Descrição |
|---|---|---|---|
| `OLLAMA_CHAT_MODEL` | `gpt-oss:120b-cloud` | build/dev | Identificador do modelo no Ollama (propriedade build-time fixed) |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | runtime | URL do daemon local do Ollama |
| `OLLAMA_TIMEOUT` | `120s` | runtime | Timeout das chamadas ao Ollama |
| `QUARKUS_HTTP_HOST` | `127.0.0.1` | runtime | Interface de bind (loopback por padrão) |
| `QUARKUS_HTTP_PORT` | `8080` | runtime | Porta HTTP do Quarkus |

> **Sobre `OLLAMA_CHAT_MODEL`:** a extensão 2.0.0 define `quarkus.langchain4j.ollama.chat-model.model-id` como `BUILD_AND_RUN_TIME_FIXED`. Em `quarkus:dev` a variável é aplicada no rebuild automático. No jar, ela precisa ser definida **antes** de `clean package`; caso contrário, o valor gravado no build é mantido.

### 7.2. Propriedades principais

| Propriedade | Valor | Motivo |
|---|---|---|
| `quarkus.http.host` | `${QUARKUS_HTTP_HOST:127.0.0.1}` | Escuta apenas em loopback por padrão |
| `quarkus.http.port` | `8080` | Porta HTTP |
| `quarkus.langchain4j.ollama.chat-model.model-id` | `${OLLAMA_CHAT_MODEL:gpt-oss:120b-cloud}` | Modelo configurável no build/dev |
| `quarkus.langchain4j.ollama.base-url` | `${OLLAMA_BASE_URL:http://localhost:11434}` | Daemon local |
| `quarkus.langchain4j.ollama.timeout` | `${OLLAMA_TIMEOUT:120s}` | Modelos cloud podem demorar |
| `quarkus.langchain4j.ollama.chat-model.temperature` | `0.2` | Respostas mais previsíveis |
| `quarkus.langchain4j.ollama.chat-model.num-predict` | `1024` | Limite de tokens gerados |
| `quarkus.langchain4j.devservices.enabled` | `false` | Impede subir container/baixar modelo automaticamente |
| `quarkus.langchain4j.ollama.devservices.enabled` | `false` | Reforça o uso do daemon local |
| `quarkus.langchain4j.ollama.log-requests` | `false` | Evita logar prompts por padrão |
| `quarkus.langchain4j.ollama.log-responses` | `false` | Evita logar respostas por padrão |
| `quarkus.swagger-ui.always-include` | `true` | Mantém o Swagger UI disponível no jar de produção |

### 7.3. Por que os Dev Services estão desabilitados?

O Quarkus LangChain4j pode subir um container Ollama e baixar o modelo automaticamente em dev/test. Neste projeto isso não serve porque:

- o modelo é **cloud** e precisa do daemon local **autenticado**;
- um container novo não teria o login do `ollama signin`;
- o projeto deve usar explicitamente o Ollama instalado na máquina.

Por isso, `quarkus.langchain4j.devservices.enabled=false` e `quarkus.langchain4j.ollama.devservices.enabled=false`.

### 7.4. Usando outro modelo cloud

Em dev mode:

```powershell
$env:OLLAMA_CHAT_MODEL = "glm-5.3:cloud"
.\mvnw.cmd quarkus:dev
```

No jar de produção, o modelo é gravado no build. Defina a variável antes de empacotar:

```powershell
$env:OLLAMA_CHAT_MODEL = "glm-5.3:cloud"
.\mvnw.cmd clean package
java -jar target\quarkus-app\quarkus-run.jar
```

Antes, registre o modelo:

```bash
ollama pull glm-5.3:cloud
```

> Para o daemon local, modelos cloud usam o sufixo `:cloud`. A disponibilidade e os preços dos modelos podem mudar; consulte a biblioteca do Ollama. Alguns modelos exigem plano/assinatura específica e podem retornar `403` (`502 ollama_forbidden`).

### 7.5. Depuração de payloads

Para ver o JSON enviado e recebido, habilite temporariamente:

```properties
quarkus.langchain4j.ollama.log-requests=true
quarkus.langchain4j.ollama.log-responses=true
```

> Esses logs podem conter dados sensíveis. Mantenha desabilitados em produção.

---

## 8. Como o Ollama Cloud é acessado

O fluxo é:

1. A aplicação chama `POST http://localhost:11434/api/chat`.
2. O daemon local identifica o sufixo `:cloud`.
3. O daemon encaminha a requisição para `https://ollama.com`.
4. A resposta volta pelo daemon para a aplicação.

Consequências importantes:

- **O Ollama precisa estar rodando** localmente. Não é a aplicação que fala diretamente com `ollama.com`.
- **A autenticação é do daemon**, feita com `ollama signin`. A aplicação não envia token.
- **O `pull` de modelo cloud não baixa pesos**; apenas registra o modelo localmente.
- **O uso é cobrado por token** e exige créditos/plano. Requisições acima do limite de concorrência podem retornar `429`.
- **Sem login (401) ou sem permissão/acesso (403)**, a aplicação traduz para `502 ollama_unauthorized` ou `502 ollama_forbidden`.
- **Sem o modelo registrado (404)**, a aplicação traduz para `502 ollama_model_not_found`.
- **Requisição inválida (400)**, a aplicação traduz para `400 ollama_invalid_request`.
- **Tempo limite (408)**, a aplicação traduz para `504 ollama_timeout`.
- **Sem o daemon ou com host não resolvido**, a aplicação traduz para `503 ollama_unavailable`.

Este projeto **não** usa a API direta `https://ollama.com/api` nem `OLLAMA_API_KEY`. Se no futuro você quiser esse modo, será necessário configurar um `ModelAuthProvider` no Quarkus LangChain4j e definir `quarkus.langchain4j.ollama.base-url=https://ollama.com` (e enviar o token), o que está fora do escopo deste hello world.

> `OLLAMA_API_KEY` serve para chamar diretamente `https://ollama.com/api` e `https://ollama.com/v1` (API compatível com OpenAI). O daemon local ignora essa chave; ele usa a sessão criada por `ollama signin`.

---

## 9. Estrutura do projeto

```text
.
├── .editorconfig
├── .gitignore
├── .mvn/
│   └── wrapper/
│       └── maven-wrapper.properties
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
    │   │   ├── OllamaExceptionMapper.java     # mapeamento 400/403/429/502/503/504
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

### 9.1. O AI Service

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

## 10. Testes

Execute:

```bash
./mvnw test
```

ou no Windows:

```powershell
.\mvnw.cmd test
```

Os testes cobrem:

- retorno `200` com a resposta do assistente (AI Service mockado);
- rejeição de corpo ausente (`400`);
- rejeição de prompt em branco (`400`);
- rejeição de prompt ausente (`400`);
- rejeição de prompt com mais de 8000 caracteres (`400`);
- exposição do endpoint no documento OpenAPI;
- mapeamento de falhas do Ollama para `400`, `429`, `502`, `503` e `504`, incluindo `401`, `403`, `404`, `408`, host desconhecido e timeout.

São 18 testes no total (6 de recurso + 12 de mapeamento de exceções).

Os testes **não chamam o Ollama**. Eles usam `@InjectMock` no `ChatAssistant` e apontam `quarkus.langchain4j.ollama.base-url` para `http://localhost:11435`, uma porta sem servidor, para garantir isolamento total.

Para um teste de integração real, suba o Ollama autenticado e faça uma chamada manual com `curl` ou pelo Swagger UI.

---

## 11. Health checks

| Endpoint | O que verifica |
|---|---|
| `GET /q/health/live` | Se a aplicação está viva |
| `GET /q/health/ready` | Aplicação + daemon do Ollama |
| `GET /q/health` | Todos os checks |

O readiness check faz `GET http://localhost:11434/api/tags` com timeout de 2 segundos. Se o daemon responder `200`, o check fica `UP`; caso contrário, `DOWN` e o endpoint retorna `503`.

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

> O health check **não** valida se o usuário está autenticado nem se o modelo específico está registrado. Ele confirma apenas que o daemon local está acessível.

---

## 12. Troubleshooting

| Sintoma | Causa provável | Solução |
|---|---|---|
| `503` com `ollama_unavailable` | Ollama parado, URL inválida ou host não resolvido | Rode `ollama serve`; teste `curl http://localhost:11434/api/tags`; confira `OLLAMA_BASE_URL` |
| `/q/health/ready` retorna `503` e `DOWN` | Daemon inacessível | Mesma solução acima |
| `502` com `ollama_unauthorized` | Sem login | Rode `ollama signin`; confira a conta e os créditos em <https://ollama.com/pricing> |
| `502` com `ollama_forbidden` | Conta/plano sem acesso ao modelo (HTTP 403) | Verifique o plano e a disponibilidade do modelo escolhido |
| `502` com `ollama_model_not_found` | Modelo não registrado | Rode `ollama pull gpt-oss:120b-cloud`; confira `ollama ls` |
| `400` com `ollama_invalid_request` | O Ollama rejeitou a requisição | Reduza o prompt e revise as opções do modelo |
| `429` com `ollama_rate_limited` | Limite de concorrência/uso | Aguarde, reduza chamadas ou ajuste o plano |
| `502` com `ollama_error` | Erro interno da nuvem | Tente novamente; verifique o status da conta/modelo no Ollama |
| `504` com `ollama_timeout` | Modelo lento ou rede | Aumente `OLLAMA_TIMEOUT` (ex.: `300s`) e tente novamente |
| `Port 8080 already in use` | Outra aplicação na porta | Use `QUARKUS_HTTP_PORT=8081` |
| Modelo trocado não tem efeito no jar | `model-id` é build-time fixed | Defina `OLLAMA_CHAT_MODEL` antes de `clean package` ou use `quarkus:dev` |
| `mvnw` não reconhecido no Windows | Chamada sem `.\` ou sem `.cmd` | Use `.\mvnw.cmd` |
| `Permission denied` no Linux/macOS | Wrapper sem permissão de execução | Rode `chmod +x mvnw` |
| Testes falham ao tentar baixar modelo | Dev Services habilitado | Confirme `quarkus.langchain4j.devservices.enabled=false` |
| Swagger não abre | URL sem barra final | Use `/q/swagger-ui/`; `/q/swagger-ui` responde `302` e redireciona |

### 12.1. Verificações rápidas

```bash
# Ollama está rodando?
curl http://localhost:11434/api/tags

# O modelo está registrado?
ollama ls

# O login está ativo?
ollama run gpt-oss:120b-cloud "Responda apenas: ok"

# A aplicação está saudável?
curl http://localhost:8080/q/health/ready

# O OpenAPI está sendo gerado?
curl http://localhost:8080/q/openapi?format=json
```

---

## 13. Limitações e próximos passos

Este é um projeto **hello world** intencionalmente enxuto. Limitações:

- **Sem memória de conversa**: cada requisição é independente. Para multi-turn, use `@MemoryId` e um `ChatMemoryProvider`.
- **Sem streaming**: a resposta é retornada de uma vez. Para SSE, adicione um `StreamingChatAssistant` e um endpoint reativo.
- **Sem autenticação/autorização**: não exponha publicamente sem proteger o endpoint.
- **Sem persistência**: não há banco de dados nem histórico.
- **Sem Docker**: por escolha do escopo, apenas Maven Wrapper. O Ollama roda no host.
- **Sem interface web própria**: a interface é o Swagger UI.

Ideias de evolução:

1. Adicionar memória por sessão com `@MemoryId` e um endpoint `DELETE /api/chat/{sessionId}`.
2. Adicionar respostas em streaming com `text/event-stream`.
3. Adicionar ferramentas (`@Tool`) para function calling.
4. Adicionar RAG com embeddings e um vector store.
5. Adicionar autenticação (API key/OIDC) e rate limiting.
6. Adicionar testes de integração com WireMock simulando o Ollama.
7. Empacotar em Docker/Compose (lembrando que o Ollama Cloud exige autenticação no daemon).

---

## 14. Segurança

- O endpoint **não possui autenticação**. Por padrão, a aplicação escuta apenas em `127.0.0.1` (`quarkus.http.host`), mas qualquer processo local pode chamá-la.
- **Não exponha publicamente** sem adicionar autenticação/autorização e rate limiting. Se precisar escutar em todas as interfaces, use `QUARKUS_HTTP_HOST=0.0.0.0` apenas de forma consciente e proteja a aplicação antes.
- O Swagger UI fica disponível no jar de produção por `quarkus.swagger-ui.always-include=true`. Se não quiser expô-lo, remova essa propriedade ou proteja o endpoint.
- O prompt é limitado a 8000 caracteres, mas isso **não** elimina prompt injection. Valide regras de negócio no código.
- Logs de request/response do Ollama ficam **desabilitados** por padrão; habilite apenas para depuração.
- Não coloque dados sensíveis em prompts sem avaliar a política de privacidade do provedor.
- O uso de modelos cloud é **cobrado por token**. Monitore créditos e limites para evitar surpresas.
- A aplicação não armazena nem envia chaves de API; a autenticação é feita pelo daemon local do Ollama.

---

## 15. Referências oficiais

- Quarkus LangChain4j — guia do Ollama: <https://docs.quarkiverse.io/quarkus-langchain4j/dev/guide-ollama.html>
- Quarkus LangChain4j — Ollama chat model: <https://docs.quarkiverse.io/quarkus-langchain4j/dev/ollama-chat-model.html>
- Quarkus LangChain4j — AI Services: <https://docs.quarkiverse.io/quarkus-langchain4j/dev/ai-services.html>
- Quarkus LangChain4j — Messages and Memory: <https://docs.quarkiverse.io/quarkus-langchain4j/dev/messages-and-memory.html>
- Quarkus — OpenAPI/Swagger UI: <https://quarkus.io/guides/openapi-swaggerui>
- LangChain4j: <https://docs.langchain4j.dev/>
- Ollama — download: <https://ollama.com/download>
- Ollama — modelos cloud: <https://docs.ollama.com/cloud/models>
- Ollama — autenticação: <https://docs.ollama.com/api/authentication>
- Ollama — preços: <https://ollama.com/pricing>
- Modelo `gpt-oss:120b-cloud`: <https://ollama.com/library/gpt-oss:120b-cloud>

---

## Licença

Este projeto é distribuído sob a **licença MIT**. Você pode copiar, usar, modificar, publicar, distribuir, sublicenciar e/ou vender o software, desde que mantenha o aviso de copyright e a permissão original. Consulte o arquivo [LICENSE](LICENSE) para o texto completo.

Copyright (c) 2026 Tiago. O titular pode ser ajustado conforme o repositório.
