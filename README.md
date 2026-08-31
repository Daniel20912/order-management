# Sistema de Gerenciamento de Encomendas para Pequenos Produtores

API REST desenvolvida para resolver um problema real: substituir o controle manual em caderno usado por uma produtora artesanal de alimentos para organizar encomendas, evitar esquecimentos e controlar a produção diária.

O primeiro (e atual) usuário do sistema é uma produtora de alimentos que, antes deste projeto, controlava todos os seus pedidos anotando em um caderno físico.

## O problema

Pequenos produtores que trabalham sob encomenda — confeiteiros, produtores de alimentos artesanais, vendedores independentes — costumam controlar pedidos de forma manual. Isso gera problemas recorrentes:

- Pedidos esquecidos ou perdidos entre páginas do caderno.
- Nenhum alerta quando o horário de entrega está próximo.
- Nenhum cálculo automático de valores, quantidades ou resumo do dia.
- Dificuldade de localizar pedidos antigos ainda pendentes.

Este projeto substitui o caderno por um sistema simples, rápido de usar e que ativamente ajuda o produtor a não esquecer nada — sem impor uma estrutura rígida de negócio que não reflete como esses profissionais realmente trabalham no dia a dia.

## Funcionalidades da v1

- **Cadastro rápido de pedidos**, com cliente, itens (produto, quantidade e valor unitário livres, sem catálogo fixo) e data de retirada.
- **Cálculo automático** de subtotais e valor total — nunca confiado ao cliente da API, sempre recalculado no backend.
- **Status de pedido livre** (`PENDENTE`, `PRONTO`, `RETIRADO`, `CANCELADO`), sem regras rígidas de transição, refletindo a informalidade real do negócio.
- **Listagem de pedidos por data** e **por status** (útil para localizar pedidos pendentes esquecidos de dias anteriores).
- **Resumo financeiro diário** (quantidade de pedidos e valor total esperado, desconsiderando cancelados).
- **Configuração de horário limite de produção**, definida livremente pelo usuário e podendo mudar a qualquer momento.
- **Alertas automáticos de prazo**: um job agendado verifica periodicamente se existem pedidos pendentes perto do horário limite configurado, e dispara uma notificação push real via Firebase Cloud Messaging para o dispositivo cadastrado.

## Arquitetura

```
                 Aplicativo Android (Kotlin)
                       |
                       |
                  API REST
               Spring Boot
                       |
          -------------------------
          |                       |
      PostgreSQL              Firebase Cloud
     (Supabase)               Messaging
```

O aplicativo Android é um cliente fino: toda a lógica de negócio, cálculo e validação vive na API. O app apenas exibe dados, envia requisições e recebe notificações push. Não é distribuído via Play Store — a instalação é feita diretamente via `.apk` (sideload).

## Decisões técnicas relevantes

Algumas decisões de design que valem ser destacadas, porque refletem escolhas conscientes de arquitetura, não falta de conhecimento das alternativas:

- **Cliente não é uma entidade própria.** Os dados do cliente (`nome`, `telefone`) são um Value Object (`@Embeddable`) embutido diretamente no pedido, não uma tabela relacional separada. Como a v1 não possui cadastro de clientes, criar uma entidade separada exigiria resolver um problema de deduplicação (duas pessoas com o mesmo nome) que não existe hoje — a estrutura atual permite evoluir para uma entidade completa no futuro sem grandes refatorações.
- **Produto não possui catálogo fixo.** Cada item de pedido carrega um `nomeProduto` livre, digitado no momento do pedido — refletindo o fato de que preços e produtos variam constantemente nesse tipo de negócio informal.
- **Valores monetários sempre recalculados no backend.** `subtotal` e `valorTotal` nunca são aceitos do cliente da API; são sempre recalculados a partir dos itens, tanto na criação quanto na edição do pedido, evitando inconsistência entre o que foi enviado e o que realmente está persistido.
- **Status de pedido sem máquina de estados.** As transições entre status são completamente livres, refletindo como o negócio realmente funciona (um cliente pode cancelar e depois voltar atrás, por exemplo).
- **Controle de alerta sem tabela de histórico.** Em vez de uma tabela dedicada de notificações, o sistema usa um único campo (`ultimaDataAlertada`) na configuração para evitar alertas repetidos no mesmo dia — resolve o problema real sem overhead de uma estrutura que não tem uso hoje.
- **Resumo diário e listagens sempre calculados em tempo real.** Nenhum valor agregado é persistido; tudo é calculado via query no momento da consulta, garantindo que nunca fique desatualizado.

## Tecnologias utilizadas

- **Java 21**
- **Spring Boot** (Web, Data JPA, Validation, Scheduler)
- **PostgreSQL**
- **Flyway** (versionamento de schema)
- **MapStruct** (mapeamento entre entidades e DTOs)
- **Lombok**
- **springdoc-openapi** (Swagger/OpenAPI)
- **Firebase Admin SDK** (envio de notificações push)
- **JUnit + Mockito** (testes automatizados)
- **Docker** (ambiente local e produção)
- **GitHub Actions** (CI/CD)

## CI/CD

O projeto conta com um pipeline de integração e entrega contínua via GitHub Actions (`.github/workflows/ci.yml`), com dois estágios:

1. **Integração contínua** (roda em todo push, em qualquer branch): compila o projeto e executa toda a suíte de testes automatizados (`mvn clean test`). Se algum teste falhar, o pipeline para aqui.
2. **Deploy contínuo** (roda apenas em push na branch `main`, e apenas se a etapa anterior passar): builda a imagem Docker da aplicação, publica no GitHub Container Registry (GHCR), e via SSH instrui a instância de produção a baixar a imagem mais recente e reiniciar o container.

Um ponto de design relevante: o **build da imagem acontece no GitHub Actions, não na instância de produção**. Como o servidor de produção é uma instância com recursos limitados, transferir a etapa de build (que exige mais CPU/memória para compilar o projeto Maven) para o runner do GitHub Actions evita sobrecarregar a máquina que efetivamente atende as requisições — a instância apenas baixa a imagem já pronta e a executa.

## Infraestrutura de hospedagem (gratuita)

O projeto é hospedado utilizando exclusivamente recursos de planos gratuitos, o que exigiu algumas decisões específicas de infraestrutura:

- **API**: hospedada em uma instância *Always Free* da Oracle Cloud Infrastructure (VM.Standard.E2.1.Micro), rodando a aplicação em container Docker. Diferente de plataformas como o Render, essa instância não "dorme" por inatividade — o que é especialmente importante aqui, já que o sistema depende de um job agendado (`@Scheduled`) rodando continuamente para a verificação de prazos.
- **Banco de dados**: [Supabase](https://supabase.com) (PostgreSQL gerenciado), plano free.
- **Monitoramento**: o [UptimeRobot](https://uptimerobot.com) é mantido fazendo ping periódico na API, não para evitar que ela durma (a instância não dorme), mas como uma camada adicional de garantia e alerta caso o serviço fique indisponível por qualquer outro motivo.
- **Recursos limitados da instância**: como a instância gratuita tem CPU e memória bastante restritos, a etapa de *build* da aplicação (compilação Maven, que exige mais recursos) acontece inteiramente no runner do GitHub Actions — a instância de produção apenas baixa a imagem Docker já compilada (publicada no GitHub Container Registry) e a executa, sem nunca precisar compilar nada localmente.
- **Limite de heap da JVM**: o container roda com `-Xmx400m -Xms200m` (definido via `JAVA_TOOL_OPTIONS` no comando de deploy), evitando que a aplicação consuma toda a memória disponível na instância, que também precisa rodar o próprio sistema operacional e o Docker.
- **Rotação de logs do container**: o `docker run` de deploy limita os logs do container (`--log-opt max-size=10m --log-opt max-file=3`), evitando que o disco da instância (também limitado) se esgote ao longo do tempo com logs acumulados.
- **Conexão com o banco via Session Pooler**: a conexão direta do Supabase, no plano free, só está disponível via IPv6 — o que causa falhas de conexão em algumas plataformas de hospedagem. A solução foi conectar através do **Supavisor em modo session** (porta `5432`), que é IPv4 mesmo no plano gratuito e mantém uma conexão física dedicada por sessão — compatível com o pool de conexões do HikariCP e com o uso de `@Transactional`/dirty checking do Hibernate, diferente do modo *transaction* do mesmo pooler, que reaproveita conexões de forma mais agressiva e pode gerar comportamento inconsistente em transações com múltiplas operações.
- **Fuso horário**: a aplicação é forçada a rodar no fuso `America/Sao_Paulo` (via propriedade de sistema da JVM), já que containers Docker normalmente rodam em UTC por padrão — sem essa configuração, a lógica de horário limite do Scheduler calcularia os alertas com 3 horas de diferença do horário real.
- **Documentação da API restrita ao ambiente local**: o Swagger UI é desabilitado em produção (`springdoc.api-docs.enabled=false` e `springdoc.swagger-ui.enabled=false`, aplicados apenas no perfil `prod`), já que a API não possui autenticação e expor a documentação interativa publicamente permitiria que qualquer pessoa testasse e alterasse dados reais diretamente pela interface do Swagger. A documentação de referência para quem não for rodar o projeto localmente está na seção [Documentação da API](#documentação-da-api) abaixo.

### Deploy contínuo

Uma limitação consciente do pipeline atual: o deploy substitui o container em execução (`docker stop` + `docker rm` + `docker run`) de forma direta, sem *health check* ou estratégia de rollback automático caso a nova imagem falhe ao subir. Isso gera uma breve janela de indisponibilidade a cada deploy. Dado o baixo tráfego do sistema (uso individual), esse trade-off foi aceito conscientemente em favor da simplicidade — uma evolução futura possível seria adicionar uma verificação de saúde pós-deploy com rollback automático para a imagem anterior em caso de falha.

## Como rodar localmente

### Pré-requisitos
- Java 21
- Docker e Docker Compose
- Maven (ou usar o wrapper do projeto, se disponível)
- Um arquivo de credencial do Firebase Admin SDK (gerado no [Console do Firebase](https://console.firebase.google.com), em *Configurações do projeto → Contas de serviço → Gerar nova chave privada*), necessário para o envio de notificações push

### Passos

1. Clone o repositório.
2. Coloque o arquivo de credencial do Firebase Admin SDK em uma pasta `secrets/` na raiz do projeto (o `.gitignore` já garante que esse arquivo nunca seja commitado).
3. Crie um arquivo `.env` na raiz do projeto com as variáveis de ambiente necessárias:
   ```
   DB_NAME=seu_banco
   DB_USER=seu_usuario
   DB_PASSWORD=sua_senha
   SPRING_PROFILES_ACTIVE=dev
   FIREBASE_CREDENTIALS_PATH=./secrets/nome-do-arquivo.json
   ```
   `FIREBASE_CREDENTIALS_PATH` aponta para o arquivo do passo anterior e é usada apenas no perfil `dev`. Em produção, a mesma credencial é fornecida de forma diferente — como uma variável `FIREBASE_CREDENTIALS_BASE64`, contendo o conteúdo do arquivo codificado em Base64 — já que a instância de produção não recebe arquivos diretamente, apenas variáveis de ambiente.
4. Suba o banco de dados local:
   ```
   docker-compose up -d
   ```
5. Rode a aplicação:
   ```
   mvn spring-boot:run
   ```
6. A API estará disponível em `http://localhost:8080`, e a documentação interativa (Swagger UI) em `http://localhost:8080/swagger-ui.html`.

O Flyway aplica as migrations automaticamente na inicialização — não é necessário nenhum passo manual de criação de schema.

> Sem a credencial do Firebase configurada, a aplicação falha ao subir — o `FirebaseConfig` inicializa o SDK no boot. Se você só precisa testar funcionalidades que não envolvem notificação, ainda assim a credencial é obrigatória para a aplicação iniciar.

## Limitações conhecidas e próximos passos

Este projeto está em constante evolução. Limitações conscientes da versão atual:

- **Sem autenticação.** Como decisão consciente de escopo (sistema utilizado por uma única pessoa, sem necessidade de múltiplos usuários ou permissões), a API não possui nenhuma camada de autenticação. Esta é uma melhoria planejada caso o sistema evolua para uso mais amplo.
- **Deploy sem estratégia de rollback automático.** Ver seção de CI/CD acima.
- **Aplicativo Android é um projeto separado.** O código do app não faz parte deste repositório — este projeto é especificamente a API, que é o foco principal do portfólio.

Funcionalidades planejadas para versões futuras:

- Integração com WhatsApp para registro automático de pedidos.
- Processamento de mensagens via IA para extração automática de dados do pedido.
- Histórico de clientes (pedidos anteriores, clientes frequentes).
- Relatórios de vendas por período e produtos mais vendidos.
- Controle de estoque de ingredientes.

## Documentação da API

Com a aplicação rodando **localmente**, a documentação completa e interativa de todos os endpoints está disponível via Swagger UI (`/swagger-ui.html`), incluindo exemplos de request e todas as respostas de erro possíveis. Em produção, o Swagger é desabilitado por questões de segurança (ver seção de infraestrutura).

Como a documentação interativa não está publicamente acessível, segue abaixo um resumo de todos os endpoints disponíveis, para consulta sem precisar rodar o projeto.

### Pedidos

#### `POST /order`
Cria um novo pedido. O valor total e os subtotais dos itens são calculados automaticamente pelo backend — nunca aceitos do cliente. O status inicial é sempre `PENDENTE`.

**Request body:**
```json
{
  "cliente": {
    "nome": "Maria Silva",
    "telefone": "55999998888"
  },
  "dataRetirada": "2026-07-12",
  "observacoes": "Sem cobertura",
  "itens": [
    { "nomeProduto": "Bolo de chocolate", "quantidade": 2, "valorUnitario": 15.00 },
    { "nomeProduto": "Pão", "quantidade": 3, "valorUnitario": 5.00 }
  ]
}
```

**Response `201 Created`:**
```json
{
  "id": 1,
  "cliente": { "nome": "Maria Silva", "telefone": "55999998888" },
  "dataRetirada": "2026-07-12",
  "observacoes": "Sem cobertura",
  "status": "PENDENTE",
  "valorTotal": 45.00,
  "itens": [
    { "id": 1, "nomeProduto": "Bolo de chocolate", "quantidade": 2, "valorUnitario": 15.00, "subtotal": 30.00 },
    { "id": 2, "nomeProduto": "Pão", "quantidade": 3, "valorUnitario": 5.00, "subtotal": 15.00 }
  ],
  "dataCriacao": "2026-07-09T14:32:00",
  "dataAtualizacao": "2026-07-09T14:32:00"
}
```

---

#### `GET /order/date?date={data}`
Lista todos os pedidos (de qualquer status) cuja data de retirada seja a informada, com os itens completos. Retorna lista vazia se não houver pedidos naquela data.

**Query param:** `date` — formato ISO `yyyy-MM-dd`

**Response `200 OK`:** lista de pedidos, no mesmo formato do response acima.

---

#### `GET /order/status?status={status}`
Lista todos os pedidos (de qualquer data) com o status informado. Utilizado, por exemplo, para localizar pedidos `PENDENTE` esquecidos de dias anteriores. Retorna lista vazia se não houver pedidos com aquele status.

**Query param:** `status` — um dos valores: `PENDENTE`, `PRONTO`, `RETIRADO`, `CANCELADO`

**Response `200 OK`:** lista de pedidos, no mesmo formato do response de criação.

---

#### `GET /order/{id}`
Retorna os dados completos de um pedido específico, incluindo seus itens.

**Response `200 OK`:** pedido, no mesmo formato do response de criação.
**Response `404 Not Found`:** pedido não encontrado para o id informado.

---

#### `PUT /order/{id}`
Atualiza um pedido existente. Substitui cliente, data de retirada, observações e a lista de itens por completo — todos os itens devem ser reenviados, mesmo os que não mudaram. O valor total é recalculado automaticamente. **O status do pedido não é alterado por esta operação.**

**Request body:** mesmo formato do `POST /order`.

**Response `200 OK`:** pedido atualizado, no mesmo formato do response de criação.
**Response `404 Not Found`:** pedido não encontrado para o id informado.

---

#### `PATCH /order/{id}/status`
Atualiza apenas o status de um pedido, sem afetar os demais campos. As transições entre status são livres, sem restrição de fluxo.

**Request body:**
```json
{ "status": "PRONTO" }
```

**Response `200 OK`:** pedido atualizado, no mesmo formato do response de criação.
**Response `404 Not Found`:** pedido não encontrado para o id informado.

---

#### `GET /order/summary?date={data}`
Retorna a quantidade de pedidos e o valor total esperado para a data informada, desconsiderando pedidos com status `CANCELADO`. Calculado dinamicamente a cada consulta, nunca persistido.

**Query param:** `date` — formato ISO `yyyy-MM-dd`

**Response `200 OK`:**
```json
{
  "data": "2026-07-12",
  "quantidadePedidos": 7,
  "valorTotalEsperado": 480.00
}
```

### Configuração

#### `GET /config`
Retorna a configuração global atual: horário limite de produção e antecedência (em minutos) do alerta de prazo. Como o sistema possui uma única configuração global, não é necessário informar nenhum identificador.

**Response `200 OK`:**
```json
{
  "horarioLimite": "17:00",
  "minutosAntecedenciaAlerta": 30
}
```

---

#### `PUT /config`
Atualiza a configuração global.

**Request body:**
```json
{
  "horarioLimite": "18:00",
  "minutosAntecedenciaAlerta": 60
}
```

**Response `200 OK`:** configuração atualizada, no mesmo formato do `GET /config`.

### Notificações

#### `POST /device-token`
Registra (ou atualiza) o token de dispositivo FCM usado para o envio de notificações push. Como o sistema é utilizado por uma única pessoa, existe apenas um token armazenado — chamadas subsequentes sempre atualizam o mesmo registro. Chamado pelo aplicativo a cada abertura.

**Request body:**
```json
{ "token": "string-longa-do-fcm" }
```

**Response `204 No Content`:** token salvo com sucesso, sem corpo de resposta.

### Tratamento de erros

Todas as respostas de erro seguem um formato padronizado:

```json
{
   "path": "/order/99",
   "method": "GET",
   "status": 404,
   "statusText": "Not Found",
   "message": "Pedido com id 99 não encontrado"
}
```

Em erros de validação de campo (`400`), o corpo inclui adicionalmente um mapa `errors`, com o nome de cada campo inválido e a respectiva mensagem:

```json
{
  "path": "/order",
  "method": "POST",
  "status": 400,
  "statusText": "Bad Request",
  "message": "Campo(s) Inválido(s)",
  "errors": {
    "dataRetirada": "não deve ser nulo"
  }
}
```

## 👤 Autor

Desenvolvido por **Daniel Oliveira**.