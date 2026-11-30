## API

Requisitos: Java 21, Docker e Docker Compose.

1. Copie `.env.example` para `.env` e preencha os segredos locais.
2. Suba as dependências: `docker compose up -d`.
3. Execute a API: `cd api` e `./mvnw spring-boot:run`.

O perfil `dev` usa PostgreSQL em `localhost:5432` e Mailpit em
`http://localhost:8025`. O healthcheck público está em
`http://localhost:8080/actuator/health`; a documentação Swagger fica disponível
somente no perfil `dev`.

Para validar o back-end: `cd api` e `./mvnw verify`. Os testes de integração
usam um PostgreSQL 16 gerenciado pelo Testcontainers.