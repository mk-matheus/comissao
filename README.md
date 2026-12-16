# Comissão

Plataforma de gestão de comissões com fluxo de cadastro e autenticação,
lançamentos, ciclos de fechamento, relatórios e histórico. O repositório reúne
o front-end PWA, a API e a documentação técnica.

## Stack

- **API:** Java 21, Spring Boot, Spring Data JPA, PostgreSQL 16 e Maven Wrapper
- **Aplicação:** Next.js 14, React 18, TypeScript, Tailwind CSS e TanStack Query
- **Serviços locais:** Docker Compose com PostgreSQL e Mailpit
- **Testes da API:** JUnit, Testcontainers e PostgreSQL 16

## Pré-requisitos

- Java 21
- Node.js e npm
- Docker com Docker Compose

## Subir o projeto

### 1. Configurar o ambiente

Na raiz, copie o arquivo de exemplo:

```bash
cp .env.example .env
```

Preencha os valores locais necessários. Em desenvolvimento, a API já possui
valores padrão do perfil `dev` para PostgreSQL e Mailpit.

### 2. Subir PostgreSQL e Mailpit

Na raiz:

```bash
docker compose up -d
```

PostgreSQL fica disponível em `localhost:5432` e a interface de e-mails em
`http://localhost:8025`.

### 3. Subir a API

```bash
cd api
./mvnw spring-boot:run
```

No Windows, use `mvnw.cmd spring-boot:run` caso o wrapper Unix não esteja
disponível diretamente no terminal.

A API roda em `http://localhost:8080`. O healthcheck público é
`http://localhost:8080/actuator/health`. No perfil `dev`, a documentação Swagger
fica disponível pela interface do Springdoc.

### 4. Subir o app

Em outro terminal:

```bash
cd app
npm install
npm run dev
```

O app fica disponível em `http://localhost:3000`. Para executar o modo de
demonstração sem a API:

```bash
cd app
NEXT_PUBLIC_MOCK=1 npm run dev
```

## Validação

API:

```bash
cd api
./mvnw verify
```

Os testes de integração usam PostgreSQL gerenciado pelo Testcontainers.

App:

```bash
cd app
npm run lint
npm run build
```

## Documentação

- [Plano de implementação](docs/plano-de-implementacao.md)
- [Contrato API/Front-end](docs/contrato-api-frontend.md)
- [Vetores de teste](docs/test-vectors/comissao.json)