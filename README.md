# StockFlow

Sistema de gestão de estoque para supermercado, desenvolvido no Projeto Integrador III.

Cliente (estudo de caso): Supermercado Irmãos Costa.
Equipe: Cauã Aparecido da Silva Duarte, Kaic Santana da Costa, Linyker Mendes Coelho e Amanda Moniele Garcia Silva.
Período: 16/08/2026 a 20/11/2026.

Protótipo no Figma: https://www.figma.com/design/IZ7Ym9kOcdTrWE07atfkR6 (página "01 Telas").

## situação

| Parte | Situação |
|---|---|
| Banco de dados | Pronto: schema, modelos conceitual e lógico, dicionário de dados, dados de exemplo e guia para o backend |
| Backend (Java 21, Spring Boot 3) | Pronto: login JWT, cadastros, entrada e saída por lote, recebimento pela nota, alertas, painel e relatórios. Contrato em `docs/api.md` |
| Frontend (React, TypeScript, Vite) | Pronto: telas ligadas à API, com leitura de QR da nota e código de barras pela câmera |

## estrutura

```
backend/
  src/main/java/br/com/stockflow/      API em Spring Boot (controller, service, repository, entity)
  src/main/resources/db/
    migration/V1__schema_inicial.sql   schema do banco, executado pelo Flyway
    dados-exemplo.sql                  dados de teste para o banco local
frontend/                              telas em React (pages, Components, services/api.ts)
docs/
  api.md                               endpoints, regras e formatos da API
  banco-de-dados.md                    tabelas, diagrama e onde cada requisito fica no banco
  dicionario-de-dados.md               cada coluna com tipo, obrigatoriedade e descrição
  guia-banco-para-o-backend.md         como o backend deve usar o banco e quais regras ficam no código
  modelo-de-dados.drawio               modelo conceitual (Chen) e modelo lógico
```

O modelo de dados abre direto no draw.io por este link:
[abrir modelo-de-dados.drawio](https://app.diagrams.net/#Uhttps%3A%2F%2Fraw.githubusercontent.com%2FLinykercs%2FStockFlow%2Fmain%2Fdocs%2Fmodelo-de-dados.drawio)

## banco de dados local

O projeto usa PostgreSQL 16, com banco `stockflow`, usuário `stockflow` e senha `stockflow`.

### 1. instalar o PostgreSQL

No Windows, pelo PowerShell:

```powershell
winget install --id PostgreSQL.PostgreSQL.16
```

O instalador pede uma senha para o usuário `postgres` (o administrador do servidor). Guarde essa senha, ela é usada no passo 2.

Em outros sistemas, baixe em https://www.postgresql.org/download/.

### 2. criar o banco e o usuário

Rode como `postgres`. No Windows, o `psql` fica em `C:\Program Files\PostgreSQL\16\bin\psql.exe`.

```sql
CREATE ROLE stockflow LOGIN PASSWORD 'stockflow';
CREATE DATABASE stockflow OWNER stockflow ENCODING 'UTF8' TEMPLATE template0;
```

Depois, conectado no banco `stockflow`, ainda como `postgres`:

```sql
CREATE EXTENSION IF NOT EXISTS pgcrypto;
```

A extensão `pgcrypto` gera o hash das senhas dos usuários de exemplo.

### 3. criar as tabelas e carregar os dados de exemplo

Conectado no banco `stockflow` com o usuário `stockflow`, rode os dois arquivos nesta ordem:

1. `backend/src/main/resources/db/migration/V1__schema_inicial.sql`
2. `backend/src/main/resources/db/dados-exemplo.sql`

Pelo terminal (Windows):

```powershell
$env:PGPASSWORD = 'stockflow'
$psql = 'C:\Program Files\PostgreSQL\16\bin\psql.exe'
& $psql -h localhost -U stockflow -d stockflow -f backend/src/main/resources/db/migration/V1__schema_inicial.sql
& $psql -h localhost -U stockflow -d stockflow -f backend/src/main/resources/db/dados-exemplo.sql
```

Também dá para abrir cada arquivo num cliente como o Beekeeper Studio ou o DBeaver e executar o conteúdo.

### 4. conferir

Conecte no cliente de banco com host `localhost`, porta `5432`, usuário `stockflow`, senha `stockflow` e banco `stockflow`. Devem aparecer 10 tabelas e 2 views. Para testar:

```sql
SELECT * FROM vw_alertas;
```

A consulta deve trazer produtos com estoque baixo, lotes vencendo e lotes vencidos.

Os usuários de exemplo são `admin@stockflow.com.br`, `gerente@stockflow.com.br` e `operador@stockflow.com.br`, todos com a senha `stockflow123`.

### recriar do zero

Para apagar tudo e começar de novo, rode como `postgres`:

```sql
DROP DATABASE stockflow;
```

E repita os passos 2 e 3.

Com o backend, o Flyway cria as tabelas sozinho quando o sistema sobe. Nesse caso, rode só o passo 2, suba o backend uma vez e depois rode o `dados-exemplo.sql`.

## rodar o sistema

Precisa do banco do passo anterior, do Java 21 e do Node 20 ou mais novo.

Backend, na pasta `backend`:

```powershell
.\mvnw.cmd spring-boot:run
```

A API sobe em http://localhost:8080 e a documentação (Swagger) fica em http://localhost:8080/docs.

Frontend, em outro terminal, na pasta `frontend`:

```powershell
npm install
npm run dev
```

O sistema abre em http://localhost:5173. O Vite repassa as chamadas de `/api` para o backend na porta 8080, então os dois precisam estar rodando. O login usa os usuários de exemplo do passo 4.

## publicar no Render

O backend sobe pelo `backend/Dockerfile` e o front como site estático. O Render define `RENDER=true` em todo serviço, e com ela o backend entra em modo produção: recusa subir com o segredo de exemplo do JWT e fecha o Swagger para quem não está logado.

Variáveis do backend:

| Variável | Para que serve |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | conexão com o PostgreSQL |
| `JWT_SEGREDO` | assina os tokens de login; texto aleatório com 32 caracteres ou mais |
| `STOCKFLOW_CORS_ORIGENS` | endereço do front, por exemplo `https://stockflow-frontend-nay4.onrender.com` |
| `GOOGLE_CLIENT_ID` | client ID do "Entrar com Google"; sem ela o login com Google fica desligado |

Variáveis do front (entram no build, então mudar exige novo deploy):

| Variável | Para que serve |
|---|---|
| `VITE_API_URL` | endereço da API, terminando em `/api` |
| `VITE_GOOGLE_CLIENT_ID` | o mesmo client ID do backend; sem ela o botão do Google não aparece |

O client ID sai do Google Cloud Console, em APIs e serviços > Credenciais > ID do cliente OAuth (tipo "Aplicativo da Web"). Em "Origens JavaScript autorizadas" entram o endereço do front no Render e `http://localhost:5173`.
