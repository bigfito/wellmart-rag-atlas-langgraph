package cloud.bigfito.rag.service.copiloto;

import org.springframework.ai.chat.model.ChatModel;

/** Permite aplicar la misma instrumentación a la instancia sin reintentos del grafo. */
@FunctionalInterface
public interface DecoradorModeloRonda {
    ChatModel envolver(ChatModel modelo);
}
