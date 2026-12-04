# 📡 Comunicação API (`comunicacao_api`)

![Java](https://shields.io)
![Spring Boot](https://shields.io)
![Spring Security](https://shields.io)
![MySQL](https://shields.io)
![Twilio](https://shields.io)
![Swagger](https://shields.io)
![Docker](https://shields.io)

Microsserviço RESTful responsável pelo **agendamento, disparo transacional e rastreamento de status de comunicações (SMS e E-mail)** dentro do ecossistema distribuído de agendamento de tarefas.

---

## 🏗️ Arquitetura e Relacionamentos no Ecossistema

O `comunicacao_api` opera de forma isolada na rede interna Docker (`backend-net`), sem expor sua porta (`8084`) nem o banco MySQL para a internet externa. Toda entrada passa pelo **BFF (`8083`)**:

```mermaid
flowchart LR
    Cliente([👤 Cliente / Swagger UI :8083]) -->|HTTPS + Bearer JWT| BFF[🚪 BFF Gateway :8083]

    subgraph Rede Interna Docker: backend-net
        BFF -->|1. Autentica / Gera JWT| Usuario[🔐 usuario-service :8080]
        BFF -->|2. OpenFeign + JWT| Com[📡 comunicacao-service :8084]
        Com -->|3. Persistência JPA| MySQL[(🗄️ mysql-comunicacao :3306)]
        Com -.->|Roadmap: Canal EMAIL| Notif[📧 notificacao-service :8082]
    end

    Com -->|4. HTTPS REST SDK| Twilio((☁️ Twilio SMS API))
```

### Papel de Cada Serviço Relacionado
* **BFF (`bff-agendador-tarefas` — Porta `8083`):** Atua como *API Gateway* e ponto único de entrada do Swagger unificado, consumindo os endpoints deste microsserviço via **OpenFeign** com repasse do token JWT.
* **Serviço de Usuários (`usuario` — Porta `8080`):** Emissor dos tokens **JWT (HS512)** validados de forma *stateless* pelo `JwtFilter` deste microsserviço usando a mesma chave compartilhada (`JWT_SECRET`).
* **Serviço de Notificação (`notificacao` — Porta `8082`):** Microsserviço externo dedicado ao envio SMTP de e-mails (integração prevista no roadmap para disparos imediatos quando `modoDeEnvio = EMAIL`).
* **Banco de Dados (`mysql-comunicacao` — Porta interna `3306`):** Armazena a tabela de comunicações (`ComunicacaoEntity`) com controle de ciclo de vida (`PENDENTE`, `ENVIADO`, `CANCELADO`).

---

## 🔄 Diagrama UML de Fluxo (`POST /comunicacao/agendar`)

```mermaid
sequenceDiagram
    autonumber
    actor U as Usuário (Swagger 8083)
    participant BFF as BFF Gateway (8083)
    participant JWT as JwtFilter (comunicacao_api)
    participant SVC as ComunicacaoService
    participant SMS as SmsService (Twilio SDK)
    participant MAIL as NotificacaoClient (OpenFeign)
    participant DB as MySQL (comunicacao1)

    U->>BFF: POST /comunicacao/agendar (JSON + Bearer Token)
    BFF->>JWT: Repassa requisição via OpenFeign
    JWT->>JWT: Valida assinatura HS512 (JWT_SECRET)
    
    alt Token Inválido ou Ausente
        JWT-->>U: 403 Forbidden
    else Token Válido
        JWT->>SVC: Encaminha ComunicacaoInDTO validado
        alt modoDeEnvio == SMS
            SVC->>SMS: enviarSms(+55DDDNUMERO, mensagem)
            SMS->>SMS: Valida Regex E.164 (^\+55\d{10,11}\$)
            alt Conta Twilio Trial (Texto Livre Bloqueado)
                SMS-->>SMS: Fallback automático para template 'sms_appointment_reminders'
            end
            SMS-->>SVC: Disparo concluído
            SVC->>SVC: Define statusEnvio = ENVIADO
        else modoDeEnvio == EMAIL
            SVC->>MAIL: POST /email (NotificacaoEmailDTO)
            MAIL-->>SVC: E-mail encaminhado ao serviço Notificação
            SVC->>SVC: Define statusEnvio = ENVIADO
        end
        SVC->>DB: INSERT INTO comunicacao (Entity via MapStruct)
        DB-->>SVC: Registro persistido (ID gerado)
        SVC-->>BFF: 200 OK (ComunicacaoOutDTO)
        BFF-->>U: Retorna JSON com ID e statusEnvio
    end
```

---

## ✅ Checklist Técnico Concluído

- [x] **1. Documentação dos Endpoints e Diagramas UML (`README.md`)** com contratos JSON, regras de validação e relacionamentos.
- [x] **2. Documentação OpenAPI / Swagger UI** integrada e centralizada no BFF (`8083`).
- [x] **3. Containerização Docker** (*multi-stage build* com `eclipse-temurin:17-jre-alpine` e execução com usuário não-root `appuser`).
- [x] **4. Integração SMS via Twilio API** com suporte a modo simulação e *fallback* para contas *Free Trial*.
- [x] **5. Integração Externa com API de E-mail (`notificacao`):** Conectado via OpenFeign quando `modoDeEnvio = EMAIL` com disparo imediato e atualização de status para `ENVIADO`.
- [x] **6. Mapeamento com MapStruct:** Conversão declarativa em tempo de compilação via `@Mapper(componentModel = "spring")`.
- [x] **7. Padronização de Erros (`GlobalExceptionHandler`):** Tratamento centralizado de validações (`400`), recursos não encontrados (`404`) e falhas de provedor (`502`).
- [x] **8. Testes Unitários:** Cobertura completa das camadas `ComunicacaoController` e `ComunicacaoService` utilizando **JUnit 5** e **Mockito**.

```

---

## 📌 Endpoints da Aplicação

Todos os endpoints abaixo exigem autenticação via cabeçalho **`Authorization: Bearer <TOKEN_JWT>`**.

### 1. Agendar e Disparar Comunicação
* **`POST /comunicacao/agendar`**
* **Responsabilidade:** Valida os dados de entrada, realiza o disparo síncrono imediato via Twilio quando `modoDeEnvio` for `SMS` (alterando o status para `ENVIADO`), ou registra a solicitação como `PENDENTE` quando `modoDeEnvio` for `EMAIL`, persistindo o histórico no MySQL.
* **Corpo da Requisição (`ComunicacaoInDTO`):**

```json
{
  "dataHoraEnvio": "04-12-2026 14:30:00",
  "nomeDestinatario": "Nome do Destinatário",
  "emailDestinatario": "usuario@email.com",
  "telefoneDestinatario": "+5521999999999",
  "mensagem": "sms_appointment_reminders",
  "modoDeEnvio": "SMS"
}
```

* **Regras e Limitações dos Campos:**
  * `dataHoraEnvio`: Formato obrigatório `dd-MM-yyyy HH:mm:ss`.
  * `telefoneDestinatario`: Padrão internacional **E.164** obrigatório com código do Brasil + DDD + número (`^\+55\d{10,11}$`, ex.: `+5521999999999`).
  * `modoDeEnvio`: Aceita os valores `SMS` ou `EMAIL`.
  * `mensagem` (**Limitação Twilio Free Trial**): Em contas gratuitas da Twilio, o provedor bloqueia texto livre via API e exige identificadores de templates pré-aprovados (ex.: `sms_appointment_reminders`), além de exigir que o celular de destino esteja verificado no painel da Twilio. Caso um texto livre seja enviado em conta Trial, o `SmsService` executa *fallback* automático para o template oficial. Em contas Twilio pagas ou no canal `EMAIL`, texto livre é aceito sem restrições.
* **Resposta (`200 OK` — `ComunicacaoOutDTO`):**

```json
{
  "id": 1,
  "dataHoraEnvio": "04-12-2026 14:30:00",
  "nomeDestinatario": "Nome do Destinatário",
  "emailDestinatario": "usuario@email.com",
  "telefoneDestinatario": "+5521999999999",
  "mensagem": "sms_appointment_reminders",
  "modoDeEnvio": "SMS",
  "statusEnvio": "ENVIADO"
}
```

---

### 2. Consultar Histórico por E-mail
* **`GET /comunicacao?emailDestinatario={email}`**
* **Responsabilidade:** Retorna a lista de todas as comunicações registradas (enviadas, pendentes ou canceladas) vinculadas ao e-mail do destinatário informado.
* **Parâmetro de Consulta (*Query Param*):** `emailDestinatario` (ex.: `usuario@email.com`).
* **Respostas:**
  * `200 OK`: Lista de objetos `ComunicacaoOutDTO`.
  * `404 Not Found`: Nenhuma comunicação encontrada para o e-mail informado.

---

### 3. Cancelar Comunicação Agendada
* **`PATCH /comunicacao/cancelar/{id}`**
* **Responsabilidade:** Realiza o cancelamento lógico de uma comunicação pelo seu identificador numérico, atualizando o campo `statusEnvio` para `CANCELADO` no MySQL sem apagar o registro de auditoria.
* **Parâmetro de Rota (*Path Variable*):** `id` (numérico, ex.: `1`).
* **Respostas:**
  * `200 OK`: Objeto `ComunicacaoOutDTO` atualizado com `"statusEnvio": "CANCELADO"`.
  * `404 Not Found`: ID não encontrado na base de dados.

---

## 📖 Documentação Interativa (Swagger / OpenAPI)

A documentação OpenAPI está configurada via `springdoc-openapi`:
* **Acesso Unificado via BFF (Recomendado):** `http://localhost:8083/swagger-ui/index.html` (seção **Comunicação (SMS / E-mail)**).
* **Acesso Direto (quando porta `8084` exposta localmente):** `http://localhost:8084/swagger-ui.html`.

---

## ⚙️ Variáveis de Ambiente e Execução via Docker

Crie um arquivo `.env` na raiz do projeto (ou no `bff-agendador-tarefas` ao rodar o ecossistema completo) com as variáveis abaixo:

```env
# Banco de Dados MySQL
COMUNICACAO_DB_URL=jdbc:mysql://mysql-comunicacao:3306/comunicacao1?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Sao_Paulo
COMUNICACAO_DB_USER=root
COMUNICACAO_DB_PASSWORD=sua_senha_mysql_segura

# Segurança JWT (Deve ser idêntica à do serviço usuario e do BFF)
JWT_SECRET=sua_chave_secreta_minimo_64_caracteres

# Provedor Twilio SMS (Use AC_FICTICIO_MODO_SIMULACAO para rodar sem conta externa)
TWILIO_ACCOUNT_SID=AC_FICTICIO_MODO_SIMULACAO
TWILIO_AUTH_TOKEN=token_ficticio_twilio
TWILIO_PHONE_NUMBER=+15005550006
```

### Subindo com Docker Compose (a partir de `bff-agendador-tarefas`)

```powershell
docker compose up -d --build mysql-comunicacao comunicacao-service bff
```

---

## ✅ Checklist Técnico e Evolução (Roadmap)

- [x] **1. Documentação dos Endpoints e Diagramas UML (`README.md`)** com contratos JSON, regras de validação e relacionamentos.
- [x] **2. Documentação OpenAPI / Swagger UI** integrada e centralizada no BFF (`8083`).
- [x] **3. Containerização Docker** (*multi-stage build* com `eclipse-temurin:17-jre-alpine` e execução com usuário não-root `appuser`).
- [x] **4. Integração SMS via Twilio API** com suporte a modo simulação e *fallback* para contas *Free Trial*.
- [ ] **5. Integração Externa com API de E-mail (`notificacao`):** Conectar via OpenFeign quando `modoDeEnvio = EMAIL` para disparo imediato e atualização de status.
- [ ] **6. Mapeamento com MapStruct:** Substituir o `ComunicacaoConverter` manual por interface `@Mapper(componentModel = "spring")`.
- [ ] **7. Padronização de Erros (`GlobalExceptionHandler`):** Centralizar o tratamento de `MethodArgumentNotValidException` (`400`), `ResponseStatusException` (`404`) e falhas de integração.
- [ ] **8. Testes Unitários:** Cobrir as camadas `ComunicacaoController` (`@WebMvcTest`) e `ComunicacaoService` / `SmsService` (`JUnit 5` + `Mockito`).
