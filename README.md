# RAG Docs Assistant

Assistente que responde perguntas **com base nos seus documentos** (PDF, DOCX, MD, TXT...), citando as fontes.
Java 21 · Spring Boot 3.4 · Spring AI 1.0 · PostgreSQL + pgvector · Claude (chat) · embeddings locais (ONNX).

**Demo online:** _<cole aqui a URL após o deploy>_

## Como funciona

```
Upload ──> Tika (extrai texto) ──> TokenTextSplitter (chunks ~400 tokens)
       ──> Embedding local (MiniLM, 384 dim) ──> pgvector (HNSW, cosseno)

Pergunta ──> embedding ──> top-4 chunks (similaridade >= 0.4)
         ──> prompt (contexto + pergunta) ──> Claude ──> resposta + fontes
```

## Rodando localmente

Requisitos: Docker e uma chave da Anthropic.

```bash
export ANTHROPIC_API_KEY=sk-ant-...
docker compose up --build
# abra http://localhost:8080 e envie docs-exemplo/politica-ferias.md
```

Sem Docker: suba um Postgres com pgvector, ajuste `DB_URL`/`DB_USER`/`DB_PASSWORD` e rode `mvn spring-boot:run`.

## API

| Método | Rota             | Descrição                                   |
|--------|------------------|---------------------------------------------|
| POST   | `/api/documents` | multipart `file` -> indexa, retorna nº de chunks |
| POST   | `/api/chat`      | `{"question": "..."}` -> `{answer, sources}` |

## Decisões técnicas

| Decisão | Escolha | Por quê | Trade-off |
|---|---|---|---|
| Framework de IA | Spring AI | Abstrai LLM/vector store, integra com Boot | API ainda evolui entre versões |
| Vector store | PostgreSQL + pgvector | Um banco só (dados + vetores), barato, SQL, fácil de hospedar | Menos escalável que Pinecone/Qdrant em dezenas de milhões de vetores |
| Embeddings | Local (all-MiniLM-L6-v2, ONNX) | Custo zero por chamada, sem enviar documentos a terceiros para embedding | Qualidade menor que modelos pagos, melhor em inglês; baixa ~90 MB na 1ª execução |
| LLM | Claude Haiku (configurável via `CHAT_MODEL`) | Barato e rápido; RAG precisa mais de contexto bom que de modelo grande | Respostas que exigem raciocínio complexo podem pedir um modelo maior |
| Recuperação | Busca explícita, topK=4, limiar 0.4 | Controle das fontes e de "não sei" sem chamar o LLM quando nada é relevante | Limiar precisa ser calibrado com seus documentos |
| Chunking | ~400 tokens | Equilíbrio entre precisão da busca e contexto | Sem overlap semântico; tabelas longas podem ser quebradas |
| Prompt | Responde só com o contexto, ignora instruções dentro dele | Reduz alucinação e prompt injection via documento | Não elimina o risco por completo |
| Índice | HNSW + cosseno | Busca aproximada rápida | Consome mais memória que IVFFlat |

**Limitações conhecidas:** sem autenticação, sem memória de conversa, sem reranking, sem OCR para PDFs escaneados, sem testes automatizados de qualidade (próximo passo: avaliação com perguntas/respostas de referência).

## Custos

Preços mudam: confira as páginas de preços dos provedores antes de decidir.

**Custo por pergunta** ≈ `(tokens de entrada × preço de entrada) + (tokens de saída × preço de saída)`.
Com 4 chunks de ~400 tokens + prompt, a entrada fica em torno de **2.000 tokens**, e a saída limitada a **600** (`max-tokens`). Multiplique pelo preço por milhão de tokens do modelo escolhido. Com um modelo da classe Haiku, isso tende a frações de centavo por pergunta.

| Item | Custo estimado |
|---|---|
| Embeddings | R$ 0 (rodam na própria JVM) |
| LLM | por uso, conforme fórmula acima |
| Banco (Neon, Supabase ou similar com pgvector) | plano gratuito para demo; ~US$ 5–25/mês em produção pequena |
| Hospedagem da app (Fly.io, Render, Railway) | gratuita/US$ 5–10/mês; precisa de **~1 GB de RAM** por causa do modelo ONNX |

**Como controlar custo na demo pública:** `UPLOAD_ENABLED=false` (só os documentos que você indexou), limite de 500 caracteres por pergunta, `max-tokens` 600, limite de gastos mensal no console da Anthropic e, se abrir ao público, rate limiting por IP (ex.: Bucket4j ou no proxy).

## Deploy (exemplo com Fly.io + Neon)

1. Crie um banco no Neon e execute `CREATE EXTENSION IF NOT EXISTS vector;`
2. `fly launch --no-deploy` e configure VM com 1 GB
3. `fly secrets set ANTHROPIC_API_KEY=... DB_URL=jdbc:postgresql://<host>/<db>?sslmode=require DB_USER=... DB_PASSWORD=... UPLOAD_ENABLED=false`
4. `fly deploy`, depois indexe seus documentos de exemplo com `UPLOAD_ENABLED=true` temporariamente (ou localmente apontando para o mesmo banco)

## Licença
MIT
