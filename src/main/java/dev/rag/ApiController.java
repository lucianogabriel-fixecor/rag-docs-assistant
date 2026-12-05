package dev.rag;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class ApiController {

    public record ChatRequest(String question) {}

    private final IngestionService ingestion;
    private final ChatService chat;
    private final boolean uploadEnabled;

    public ApiController(IngestionService ingestion, ChatService chat,
                         @Value("${app.upload-enabled:true}") boolean uploadEnabled) {
        this.ingestion = ingestion;
        this.chat = chat;
        this.uploadEnabled = uploadEnabled;
    }

    @PostMapping("/documents")
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file) {
        if (!uploadEnabled) {
            return ResponseEntity.status(403).body(Map.of("error", "Upload desativado nesta demo."));
        }
        return ResponseEntity.ok(Map.of("chunks", ingestion.ingest(file)));
    }

    @PostMapping("/chat")
    public ResponseEntity<?> ask(@RequestBody ChatRequest req) {
        if (req.question() == null || req.question().isBlank() || req.question().length() > 500) {
            return ResponseEntity.badRequest().body(Map.of("error", "Pergunta vazia ou maior que 500 caracteres."));
        }
        return ResponseEntity.ok(chat.ask(req.question()));
    }
}
