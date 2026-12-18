# oficina-mecanica-autenticacao

Autenticação do cliente da oficina mecânica pelo CPF: uma função serverless em Java na AWS Lambda que confere o documento, consulta o cliente no banco e emite um JWT, o autorizador que valida esse token na borda, e o API Gateway que é a entrada pública da solução. Provisionado por Terraform e publicado pelo GitHub Actions.

É um dos quatro repositórios da solução (ADR-030):

| Repositório | O que contém |
|---|---|
| [`oficina-mecanica-api`](https://github.com/paulo-juchimiuk/oficina-mecanica-api) | a aplicação, os manifestos do Kubernetes, os RFCs e os ADRs |
| [`oficina-mecanica-infra-kubernetes`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes) | a rede, o cluster EKS e o balanceador interno |
| [`oficina-mecanica-infra-banco`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco) | o banco de dados gerenciado (Amazon RDS for PostgreSQL) |
| **`oficina-mecanica-autenticacao`** | **este: a função de autenticação por CPF, o autorizador e o API Gateway** |

As decisões que este repositório materializa estão no [`docs/decisoes.md`](https://github.com/paulo-juchimiuk/oficina-mecanica-api/blob/main/docs/decisoes.md) da aplicação: ADR-033 (a autenticação do cliente por CPF), ADR-034 (os dois emissores de token), ADR-035 (a função em Java), ADR-036 (a borda) e ADR-030, 032 e 037 (os repositórios, a pipeline e as branches), com a proposta que os originou no RFC-003.

## O que a função faz

`POST /autenticacao`, pelo API Gateway, com o corpo `{"documento": "10433218100"}`:

| Situação | Resposta |
|---|---|
| CPF ou CNPJ válido, de cliente cadastrado e ativo | `200` com `{"token": "...", "expiraEm": "..."}` |
| corpo que não é JSON, sem o campo `documento`, ou documento com formato ou dígito verificador inválido | `400` com `{"codigo": "DOCUMENTO_INVALIDO", "mensagem": "..."}` |
| documento válido sem cliente cadastrado | `401` com `CLIENTE_NAO_CADASTRADO` |
| cliente cadastrado e inativo | `403` com `CLIENTE_INATIVO` |
| falha ao consultar o banco ou o Secrets Manager | `500` com `ERRO_INTERNO`, sem detalhe na resposta |

O documento vai só com dígitos, como no cadastro da aplicação, e a validação é o mesmo algoritmo do `Documento` dela: 11 dígitos para CPF, 14 para CNPJ, os dois dígitos verificadores, e recusa da sequência de dígitos iguais. O CNPJ é aceito porque o cadastro aceita pessoa jurídica (ADR-006); a demonstração autentica com CPF.

**O token** é um JWT HS256 com `iss` igual a `oficina-mecanica-autenticacao`, `sub` igual ao documento, `perfil` igual a `CLIENTE`, e validade de 60 minutos. O segredo de assinatura é deste repositório, e não o do JWT de funcionário da aplicação (ADR-034).

**O autorizador** confere o token das chamadas às rotas do cliente, no formato 2.0 do API Gateway, e responde `{"isAuthorized": true}` só para um token com a assinatura deste segredo, o emissor certo, o perfil `CLIENTE` e dentro da validade. Qualquer outro, inclusive o token de funcionário, é recusado com `403` pelo gateway antes de chegar à aplicação, e a ausência do cabeçalho `Authorization` é recusada com `401`. O gateway guarda a resposta do autorizador por até 300 segundos para o mesmo cabeçalho, e a aplicação valida o mesmo token de novo, a cada chamada, e confere que a Ordem de Serviço é do cliente do `sub` (ADR-034).

**O log** de cada chamada é uma linha JSON com o `requestId` do API Gateway, o evento, o resultado e o documento mascarado, com só os dois últimos dígitos visíveis.

## As rotas do gateway

| Rota | Destino | Autorizador |
|---|---|---|
| `POST /autenticacao` | a função | nenhum |
| `GET /api/v1/acompanhamento/{codigo}`, `POST /api/v1/acompanhamento/{codigo}/orcamento/aprovacao`, `POST /api/v1/acompanhamento/{codigo}/orcamento/reprovacao` | a aplicação | **o do cliente** |
| `GET /acompanhamento.html` | a aplicação | nenhum: é a página estática que pede o CPF |
| `POST /api/v1/auth/login`, `GET /swagger-ui.html`, `GET /swagger-ui/{proxy+}`, `GET /v3/api-docs`, `GET /v3/api-docs/{proxy+}` | a aplicação | nenhum |
| `ANY /api/v1/{proxy+}` | a aplicação | nenhum no gateway: a aplicação exige o JWT de funcionário, como antes |

A rota mais específica vence a genérica. O gateway acrescenta a cada chamada à aplicação o cabeçalho `X-Request-Id` com o id da requisição, e grava um log de acesso em JSON com o mesmo id, a rota, o status, a latência da integração e o erro do autorizador.

## Tecnologias

| Tecnologia | Versão | Para quê |
|---|---|---|
| Java | 25, fixada em [`.sdkmanrc`](.sdkmanrc) (25.0.4) | a função, no runtime `java25` da Lambda (ADR-035) |
| Maven | 3.9.9 | o build e o pacote, um jar com as dependências |
| AWS Lambda | `java25`, 2048 MB, SnapStart em versão publicada com alias | as duas funções |
| Amazon API Gateway | HTTP API, VPC Link | a entrada pública e o caminho até o balanceador interno |
| `aws-lambda-java-core` e `aws-lambda-java-events` | 1.4.1 e 3.17.0 | os handlers e os eventos do gateway |
| AWS SDK for Java | 2.61.0 | a leitura dos segredos |
| jjwt | 0.13.0 | a emissão e a validação do JWT |
| Driver JDBC do PostgreSQL | 42.7.15 | a consulta do cliente |
| JUnit, AssertJ, Testcontainers e `aws-lambda-java-tests` | 6.1.3, 3.27.7, 2.0.5 e 1.1.2 | os testes, inclusive contra um PostgreSQL 18 real e com os eventos do gateway no formato real |
| Terraform | 1.16.1, providers `aws` 6.72.0 e `random` 3.9.1 | o provisionamento |
| GitHub Actions | runner `ubuntu-24.04` | a conferência, a publicação e os botões |

**Dockerfile não se aplica:** a função vai em pacote zip, um jar, porque a aula de serverless desaconselha a imagem de contêiner na Lambda, que gasta mais memória e mais CPU para o mesmo trabalho (ADR-035).

## O que é criado

Em [`infra/`](infra/):

| Arquivo | O que é |
|---|---|
| `funcao.tf` | as duas funções, `oficina-autenticacao` e `oficina-autorizador`, do mesmo jar com handlers diferentes, cada uma com a própria role, o próprio log group e o alias `atual` da versão publicada, que é o que o gateway invoca; a de autenticação roda nas sub-redes privadas da VPC, e a do autorizador fora dela, porque só valida assinatura |
| `gateway.tf` | o HTTP API, o estágio `$default` com o log de acesso, o VPC Link nas sub-redes públicas, a integração com o listener do balanceador, a integração com a função e o autorizador |
| `rotas.tf` | as rotas da tabela acima |
| `rede.tf` | o security group da função, com saída só para o banco e para o endpoint; a regra de entrada no banco a partir da função; o endpoint de VPC do Secrets Manager, com DNS privado, numa sub-rede privada; o security group do VPC Link e a regra de entrada no balanceador a partir dele |
| `segredos.tf` | o segredo de assinatura do token do cliente, `oficina/autenticacao/jwt-segredo`, gerado pelo Terraform |
| `contrato.tf` | `/oficina/gateway/url` e `/oficina/autenticacao/segredo-jwt-arn`, para a aplicação |
| `contrato-lido.tf` | a rede, o balanceador e o banco, lidos do contrato que os outros dois repositórios de infraestrutura escrevem |

**Por que a função lê o banco e não chama a aplicação:** o enunciado pede consultar a existência e o status do cliente na base de dados. Ela lê com o papel `autenticacao`, que só tem `SELECT` na tabela `cliente`, com a senha do Secrets Manager e conexão cifrada, e o segredo chega a ela pelo endpoint de VPC, porque uma função dentro da VPC não tem saída para a internet (ADR-035).

## O desenho

![Diagrama de contêineres deste repositório: o cliente chama o API Gateway, que leva a autenticação à função, valida o token no autorizador e encaminha à API REST; a função lê o cliente no banco e as duas funções leem os segredos](docs/arquitetura/autenticacao.svg)

O desenho segue o Container Diagram do C4 Model, recortado na fronteira deste repositório:
- **dentro dela:** o API Gateway, o autorizador, a função de autenticação e os segredos;
- **fora dela:** a API REST e o banco, que vêm dos outros repositórios.

Os funcionários também entram por este gateway, pelas rotas sem autorizador da tabela "As rotas do gateway"; o desenho mostra o caminho do cliente. Esse caminho, do CPF ao acompanhamento da Ordem de Serviço, mensagem a mensagem, está no [diagrama de sequência da autenticação](https://github.com/paulo-juchimiuk/oficina-mecanica-api/blob/main/docs/arquitetura/sequencia-autenticacao.svg), no repositório da aplicação.

## A ordem com os outros repositórios

Este repositório sobe depois do banco e antes da publicação da aplicação, porque lê o balanceador e o banco, e a aplicação lê dele o segredo do token do cliente e o endereço do gateway (ADR-032):

1. [`oficina-mecanica-infra-kubernetes`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes), `apply`;
2. [`oficina-mecanica-infra-banco`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco), `apply`;
3. **este repositório**, `apply`;
4. [`oficina-mecanica-api`](https://github.com/paulo-juchimiuk/oficina-mecanica-api), a publicação da aplicação.

Para derrubar, a ordem inversa: este primeiro, depois o banco, depois o cluster.

## Pré-requisitos

| Ferramenta | Versão | Por quê |
|---|---|---|
| Java e Maven | 25 e 3.9.9 | o build e os testes; com SDKMAN, `sdk env` na raiz |
| Docker | qualquer versão recente | os testes de integração, com Testcontainers |
| Conta AWS e `aws` CLI | 2.x, testado com 2.37.9 | o provisionamento |
| Terraform | 1.16 ou superior | declarado em `required_version` |
| `curl` e `jq` | testados com 8.5.0 e 1.8.1 | a conferência pelo gateway |

**O cluster e o banco precisam estar de pé**, pelos dois repositórios de infraestrutura. O bucket do estado e a role da pipeline são os mesmos dos quatro repositórios, criados uma vez por conta, como o README do [cluster](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes#uma-vez-por-conta-antes-do-primeiro-apply) descreve; a chave do estado deste é `autenticacao/terraform.tfstate`.

**Custo:** o endpoint de VPC, cerca de US$ 0,01 por hora de pé; o gateway, US$ 1,00 por milhão de chamadas; a função, centavos por sessão de uso.

## Os testes

```bash
mvn verify
```

Os testes de unidade cobrem o documento, os dois casos de uso, o token (emissão, validade, outro emissor, outro segredo, sem assinatura, expirado) e os dois handlers com os eventos do gateway no formato real, carregados como o runtime da Lambda os carrega. O teste de integração consulta o cliente num PostgreSQL 18 em contêiner, com o papel só de leitura.

## Como aplicar pelo terminal

```bash
mvn -B -DskipTests package
cp infra/backend.hcl.example infra/backend.hcl
terraform -chdir=infra init -backend-config=backend.hcl
terraform -chdir=infra fmt -check && terraform -chdir=infra validate
terraform -chdir=infra plan -out=plano.tfplan
terraform -chdir=infra apply plano.tfplan
```

O `package` gera `target/autenticacao.jar`, que o Terraform envia às duas funções. No `backend.hcl` vai o nome do bucket do estado. **O `apply` levou 4m17s na medição**, e termina imprimindo o endereço do gateway, que muda a cada subida do ambiente. O mesmo `apply` roda pela pipeline, pelo botão do workflow "Infraestrutura".

Todos os comandos deste README rodam da raiz do repositório; por isso o Terraform é chamado com `-chdir=infra`.

## Como conferir

Com a aplicação publicada, pelo endereço do gateway:

```bash
URL=$(aws ssm get-parameter --name /oficina/gateway/url --query Parameter.Value --output text)
curl -s -o /dev/null -w '%{http_code}\n' "$URL/api/v1/acompanhamento/ACMP-8731a4acc01cc83d57ec255987403be8"
curl -s -X POST "$URL/autenticacao" -H 'Content-Type: application/json' -d '{"documento":"10433218100"}'
TOKEN=$(curl -s -X POST "$URL/autenticacao" -H 'Content-Type: application/json' -d '{"documento":"10433218100"}' | jq -r .token)
curl -s -H "Authorization: Bearer $TOKEN" "$URL/api/v1/acompanhamento/ACMP-8731a4acc01cc83d57ec255987403be8"
```

A primeira chamada devolve `401`, barrada no gateway sem token; a segunda, o token; a última, a Ordem de Serviço da cliente desse CPF, que a carga de demonstração deixa recebida.

**A aprovação pelo cliente, no navegador:** abra o endereço abaixo, informe o CPF `08386379499`, da cliente dona da Ordem de Serviço que a carga deixa aguardando aprovação, e aprove ou recuse o orçamento de R$ 543,90. A página chama `POST /autenticacao` e depois as rotas do cliente com o token.

```bash
echo "$URL/acompanhamento.html?codigo=ACMP-e5a312adaec084e9ea783e0ff3f142a6"
```

Os logs:

```bash
aws logs tail /aws/lambda/oficina-autenticacao --since 10m --format short
aws logs tail /aws/apigateway/oficina --since 10m --format short
```

## Como destruir

Antes do banco e do cluster, que este repositório lê.

```bash
terraform -chdir=infra plan -destroy -out=destruicao.tfplan
terraform -chdir=infra apply destruicao.tfplan
```

**Ela levou de 3m58s a 21m33s nas medições.** A AWS libera as interfaces de rede de uma função em VPC de alguns minutos a mais de vinte depois de a função sair, e o security group dela só sai depois disso. A mesma destruição roda pelo botão do workflow "Infraestrutura", e a conferência de que nada ficou cobrando está no README do [cluster](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes#como-destruir).

## A pipeline

Dois workflows do GitHub Actions, em runner hospedado pelo GitHub (`ubuntu-24.04`), entrando na AWS por OIDC, sem chave guardada (ADR-032):

- [`.github/workflows/ci.yml`](.github/workflows/ci.yml), o **"CI"**. Em todo pull request para `main` ou `homologacao`, o job **Conferência** roda `mvn verify`, com os testes de integração, e `init -backend=false`, `fmt -check` e `validate` do Terraform, sem credencial. Em todo push nessas duas branches, o job **Publicação** assume a role no ambiente da branch e procura no contrato o listener do balanceador e o endereço do banco. **Se os dois existem, empacota a função e aplica o plano salvo**, escrevendo o endereço do gateway no resumo. **Se falta algum, escreve "Publicação pulada: o ambiente está derrubado." e termina verde**; um erro da AWS na consulta falha o job.
- [`.github/workflows/infra.yml`](.github/workflows/infra.yml), o **"Infraestrutura"**. Só pelo botão **Run workflow**, com a escolha entre `apply` e `destroy`. Empacota a função antes do Terraform nos dois casos, porque o Terraform calcula a soma do pacote até para destruir.

As duas branches, `homologacao` e `main`, só recebem mudança por pull request e publicam nos ambientes do GitHub `homologacao` e `producao`, que apontam para o mesmo ambiente na AWS (ADR-037). Os workflows leem dois segredos do repositório: `AWS_ROLE_ARN` e `TF_STATE_BUCKET`.

**Deploy ativo:** o ambiente é efêmero, criado e destruído a cada sessão de uso, e o endereço do gateway muda a cada subida. Ele sai no resumo da execução do `apply` e no parâmetro `/oficina/gateway/url`. A evidência de cada publicação é a execução dela na aba **Actions** deste repositório. Um merge com o ambiente derrubado termina verde com a publicação pulada, então a execução mais recente pode não ser uma publicação. A última que publicou, com o ambiente de pé, é a [CI #6](https://github.com/paulo-juchimiuk/oficina-mecanica-autenticacao/actions/runs/49879238602), de 16/12/2026.

## As APIs

A rota desta função está descrita acima, em "O que a função faz". As da aplicação estão no contrato OpenAPI, [`openapi.yaml`](https://github.com/paulo-juchimiuk/oficina-mecanica-api/blob/main/openapi.yaml), servido pelo Swagger da própria aplicação, em `/swagger-ui.html` pelo gateway, e a forma de chamá-las está no README do [`oficina-mecanica-api`](https://github.com/paulo-juchimiuk/oficina-mecanica-api). A collection do Postman, [`oficina-demo.postman_collection.json`](https://github.com/paulo-juchimiuk/oficina-mecanica-api/blob/main/docs/oficina-demo.postman_collection.json), chama esta rota e as da aplicação pelo gateway, com o endereço dele na variável `gateway`.
