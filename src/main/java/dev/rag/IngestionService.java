package dev.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Pipeline de ingestão: extrair texto (Tika) -> dividir em chunks -> gerar embeddings -> gravar no pgvector. */
@Service
public class IngestionService {

    private final VectorStore store;
    // chunk de ~400 tokens: cabe bem no modelo de embedding (MiniLM) e mantém contexto coeso
    private final TokenTextSplitter splitter = new TokenTextSplitter(400, 100, 5, 10_000, true);

    public IngestionService(VectorStore store) {
        this.store = store;
    }

    public int ingest(MultipartFile file) {
        List<Document> chunks = splitter.apply(new TikaDocumentReader(file.getResource()).get());
        chunks.forEach(c -> c.getMetadata().put("source", file.getOriginalFilename()));
        store.add(chunks); // o embedding é calculado aqui, localmente
        return chunks.size();
    }
}
