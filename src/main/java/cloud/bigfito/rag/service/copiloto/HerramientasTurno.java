package cloud.bigfito.rag.service.copiloto;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import cloud.bigfito.rag.service.copiloto.herramientas.EjecutorHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.PedidoHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.ProductoHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.RegistroHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.ResultadoHerramienta;
import cloud.bigfito.rag.service.orquestacion.canal.FalloCanal;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage.ToolResponse;
import org.springframework.ai.chat.model.ToolContext;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Un contexto y un saldo por turno. Solo salen del proceso alias de un uso y categorías. */
final class HerramientasTurno {
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).build();

    private final EjecutorHerramientas ejecutor;
    private final PedidoHerramientas pedidos;
    private final ProductoHerramientas productos;
    private final ToolContext contexto;
    private final RegistroHerramientas registro = new RegistroHerramientas();
    private final Set<String> ids = new HashSet<>();
    private final ArrayDeque<Solicitud> pendientes = new ArrayDeque<>();
    private final List<ToolResponse> resultados = new ArrayList<>();
    private Solicitud autorizada;

    HerramientasTurno(EjecutorHerramientas ejecutor, PedidoHerramientas pedidos,
            ProductoHerramientas productos, Long clienteId) {
        this.ejecutor = ejecutor;
        this.pedidos = pedidos;
        this.productos = productos;
        this.contexto = ejecutor == null ? null : ejecutor.nuevoContexto(clienteId, registro);
    }

    RegistroHerramientas registro() {
        return registro;
    }

    void ofrecer(ChatClient.ChatClientRequestSpec solicitud) {
        if (disponibles()) {
            solicitud.tools(pedidos, productos).toolContext(contexto.getContext());
        }
    }

    private boolean disponibles() {
        return contexto != null && pedidos != null && productos != null;
    }

    int llamadas() {
        return disponibles() ? ejecutor.intentos(contexto) : 0;
    }

    private int saldo() {
        return Math.min(3, disponibles() ? ejecutor.maximo() : 3) - llamadas();
    }

    boolean recibir(List<ToolCall> lote) {
        try {
            for (ToolCall llamada : lote) {
                if (llamada.id() == null || llamada.id().isBlank() || !ids.add(llamada.id())
                        || !"function".equals(llamada.type()) || llamada.name() == null || llamada.name().isBlank()
                        || llamada.arguments() == null) {
                    throw new FalloCanal("MODEL");
                }
                JsonNode args = JSON.readTree(llamada.arguments());
                if (!args.isObject()) throw new FalloCanal("MODEL");
                if (lote.size() <= saldo()) {
                    pendientes.add(new Solicitud(UUID.randomUUID().toString(), llamada, args));
                }
            }
        } catch (JacksonException ex) {
            throw new FalloCanal("MODEL");
        }
        return !pendientes.isEmpty();
    }

    List<Map<String, String>> referencias() {
        return pendientes.stream().map(s -> Map.of("ref", s.ref(), "category", s.categoria())).toList();
    }

    String siguiente() {
        if (autorizada != null) return "EXECUTE_" + autorizada.categoria();
        return pendientes.isEmpty() ? "CALL_MODEL" : "VALIDATE_TOOL";
    }

    Map<String, Object> validar(String ref) {
        Solicitud solicitud = cabeza(ref);
        if (autorizada != null) throw new FalloCanal("PROTOCOL");
        if (permitida(solicitud)) autorizada = solicitud;
        return Map.of("ref", ref, "allowed", autorizada != null, "category", solicitud.categoria());
    }

    private Solicitud cabeza(String ref) {
        Solicitud primera = pendientes.peek();
        if (primera == null || !primera.ref().equals(ref)) throw new FalloCanal("PROTOCOL");
        return primera;
    }

    private boolean permitida(Solicitud s) {
        if (!disponibles() || saldo() <= 0) return false;
        boolean cliente = ejecutor.clienteId(contexto) != null;
        return switch (s.llamada().name()) {
            case "detalle_pedido" -> cliente && s.args().size() == 1 && s.folio().matches("(?i)WM-[0-9]{2,20}");
            case "pedidos_cliente" -> cliente && s.args().isEmpty();
            case "precio_producto" -> s.args().size() == 2 && s.sku().matches("[a-zA-Z0-9_-]{1,64}")
                    && s.pais().matches("[a-zA-Z]{2}");
            case "catalogo_productos" -> s.args().size() == 1 && s.pais().matches("[a-zA-Z]{2}");
            default -> false;
        };
    }

    Map<String, Object> ejecutar(String op, String ref, Runnable comprobar) {
        Solicitud s = cabeza(ref);
        if (s != autorizada || !op.equals(siguiente())) throw new FalloCanal("PROTOCOL");
        autorizada = null;
        if (!permitida(s)) throw new FalloCanal("AUTH");
        comprobar.run();
        ResultadoHerramienta resultado = switch (s.llamada().name()) {
            case "detalle_pedido" -> pedidos.detallePedido(s.folio(), contexto);
            case "pedidos_cliente" -> pedidos.pedidosCliente(contexto);
            case "precio_producto" -> productos.precioProducto(s.sku(), s.pais(), contexto);
            case "catalogo_productos" -> productos.catalogoProductos(s.pais(), contexto);
            default -> throw new FalloCanal("PROTOCOL");
        };
        comprobar.run();
        String estado = switch (resultado.estado()) {
            case "ENCONTRADO" -> resultado.datos() instanceof List<?> lista && lista.isEmpty() ? "EMPTY" : "OK";
            // La consulta filtrada no distingue folios de otro cliente de los inexistentes.
            case "NO_ENCONTRADO" -> "ORDER".equals(s.categoria()) ? "DENIED" : "EMPTY";
            case "SIN_CLIENTE" -> "DENIED";
            default -> throw new FalloCanal("SERVICE");
        };
        pendientes.remove();
        if (!"DENIED".equals(estado)) {
            resultados.add(new ToolResponse(s.llamada().id(), s.llamada().name(), JSON.writeValueAsString(resultado)));
        }
        return Map.of("ref", ref, "calls", llamadas(), "result", estado);
    }

    ToolResponseMessage completarLote() {
        var mensaje = ToolResponseMessage.builder().responses(List.copyOf(resultados)).build();
        resultados.clear();
        return mensaje;
    }

    void invalidar() {
        pendientes.clear();
        autorizada = null;
        resultados.clear();
    }

    private record Solicitud(String ref, ToolCall llamada, JsonNode args) {
        String categoria() {
            return switch (llamada.name()) {
                case "detalle_pedido", "pedidos_cliente" -> "ORDER";
                case "precio_producto", "catalogo_productos" -> "PRODUCT";
                default -> "OTHER";
            };
        }

        String folio() { return cadena("folio"); }
        String sku() { return cadena("sku"); }
        String pais() { return cadena("pais"); }

        private String cadena(String clave) {
            JsonNode valor = args.path(clave);
            return valor.isString() ? valor.asString() : "";
        }
    }
}
