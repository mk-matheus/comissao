# Comissão — front-end (Next.js PWA)

Mobile-first, com sidebar no desktop. Next.js 14 (App Router) + TypeScript estrito + Tailwind + TanStack Query + big.js.

## Rodar
```bash
cd frontend && npm install
cp .env.example .env.local      # API_URL aponta para o Spring (padrão http://localhost:8080)
npm run dev                     # contra o back real (proxy same-origin /api/v1 → API_URL)
NEXT_PUBLIC_MOCK=1 npm run dev  # modo demonstração, sem back-end
```
Com o back real, suba antes `docker compose up -d` e `./mvnw spring-boot:run` (veja o README da raiz).

## Estrutura
- `src/app/(publico)` login e cadastro (com verificação por código) · `src/app/(app)` dashboard, lançamentos, histórico, ciclos (fechar em 3 etapas), relatórios, mais, configuração de ciclo
- `src/lib` `api` (token em memória + refresh silencioso), `money` (big.js, HALF_UP, espelha o back), `erros` (mensagens por `code`), `mock` (modo demonstração)
- `src/components` UI base, combobox acessível, formulário de lançamento, gráfico de ciclos

## Design
Tokens da referência visual (primária `#0F766E`, Inter, raios 20/14/16) em `tailwind.config.ts`. O verde fica reservado ao dinheiro a receber e às ações principais.

## Fora desta entrega
Recuperar senha, login com Google, CRUD completo de serviços/clientes/tipos de desconto (hoje criados inline nos combos), construtor de relatórios, testes (Vitest/Playwright/MSW) e CI do front.
