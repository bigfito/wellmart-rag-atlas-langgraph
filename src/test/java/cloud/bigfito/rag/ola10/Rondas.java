package cloud.bigfito.rag.ola10;

import cloud.bigfito.rag.service.copiloto.herramientas.*;
import cloud.bigfito.rag.model.pedido.PedidoDetalle;
import cloud.bigfito.rag.repository.copiloto.herramientas.CopilotoPedidoRepository;
import java.util.*;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.ToolResponseMessage.ToolResponse;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import static cloud.bigfito.rag.ola10.Canal.JSON;

/** Doble del proveedor. El registro y las dos herramientas son los de la aplicación. */
final class Rondas implements ChatModel {
    private final ClonPostgres pg;
    private final PedidoHerramientas order;
    private final ProductoHerramientas product;
    private final ToolContext context;
    private final ChatClient client;
    private final List<Message> history = new ArrayList<>();
    private final Deque<ToolCall> pending = new ArrayDeque<>();
    private final List<ToolResponse> answers = new ArrayList<>();
    private final String[] batches;
    private final boolean customer;
    private final boolean injectIdentity;
    private volatile boolean cancelled;
    private final String scenario;
    private final RegistroHerramientas registro = new RegistroHerramientas();
    private boolean auto;
    private String respuesta;
    private List<Message> primeraEntrada;
    Runnable duranteLectura = () -> {};
    static final class FalloSimulado extends RuntimeException {}
    private String lastOp;
    private String lastRef;
    private int lastSeq;
    private Map<String,Object> lastResult;
    private final Set<String> seen = new LinkedHashSet<>();
    private boolean authorized;
    int rounds, calls;

    Rondas(ClonPostgres pg, String scenario, String... batches) {
        this.pg = pg;
        this.scenario = scenario;
        this.batches = batches;
        var executor = new EjecutorHerramientas(3);
        check(pg!=null || batches.length==0);
        customer = pg!=null && !scenario.equals("anonimo");
        injectIdentity = scenario.equals("identidad");
        context = executor.nuevoContexto(customer ? (scenario.equals("ajeno") ? pg.otroCliente : pg.cliente)
                : null, registro);
        client = ChatClient.builder(this).defaultOptions(ToolCallingChatOptions.builder()).build();
        history.add(new UserMessage("Consulta sintética de 10B"));
        if (pg==null) {
            order=null;
            product=null;
            return;
        }
        var repo = new CopilotoPedidoRepository(pg.jdbc) {
                    @Override
                    public Optional<PedidoDetalle> pedidoPorFolio(String folio,long id) {
                        if (scenario.equals("fallo")) throw new FalloSimulado();
                        var row=TrazaB12.actual().medir(TrazaB12.Fase.JDBC,
                                () -> super.pedidoPorFolio(folio,id));
                        duranteLectura.run();
                        return row;
                    }
                };
        order = new PedidoHerramientas(repo, executor);
        product = new ProductoHerramientas(pg.pedidos, executor);
    }

    @Override
    public ToolCallingChatOptions getOptions() { return ToolCallingChatOptions.builder().build(); }

    @Override
    public ChatResponse call(Prompt prompt) {
        var messages = prompt.getInstructions();
        if (!auto && rounds==0) {
            primeraEntrada = List.copyOf(messages);
            if (scenario.equals("historial")) check(primeraEntrada.stream()
                    .anyMatch(m -> "Pregunta previa 99".equals(m.getText())));
        } else if (!auto) {
            check(messages.size()>primeraEntrada.size());
            check(messages.subList(0,primeraEntrada.size()).equals(primeraEntrada));
        }
        check(messages.stream().filter(UserMessage.class::isInstance)
                .filter(m -> "Consulta sintética de 10B".equals(m.getText())).count() == 1);
        var ids = messages.stream().filter(ToolResponseMessage.class::isInstance)
                .map(ToolResponseMessage.class::cast).flatMap(m -> m.getResponses().stream())
                .map(ToolResponse::id).toList();
        if (auto) calls = registro.llamadas().size();
        check(ids.size() == calls && (auto || ids.equals(new ArrayList<>(seen))));
        var requested = new ArrayList<ToolCall>();
        if (rounds < batches.length) {
            for (char kind : batches[rounds].toCharArray()) {
                var args = kind == 'O' ? Map.of("folio", pg.folio) : Map.of("sku",pg.sku,"pais",pg.pais);
                if (injectIdentity) args = Map.of("folio",pg.folio,"clienteId","otro");
                requested.add(new ToolCall(UUID.randomUUID().toString(), "function",
                        kind == 'O' ? "detalle_pedido" : "precio_producto", JSON.writeValueAsString(args)));
            }
        }
        rounds++;
        if (scenario.equals("proveedor")) throw new FalloSimulado();
        respuesta = switch (scenario) {
            case "invalida" -> "Respuesta [FAQ-DEVO-999]";
            case "ausente" -> "Respuesta";
            default -> "Respuesta [FAQ-DEVO-001]";
        };
        var message = requested.isEmpty() ? new AssistantMessage(respuesta)
                : AssistantMessage.builder().content("").toolCalls(requested).build();
        return new ChatResponse(List.of(new Generation(message)));
    }

    boolean verificar() {
        return "Respuesta [FAQ-DEVO-001]".equals(respuesta);
    }

    void automatico(Atlas10B atlas, Atlas10B.Turno t) {
        auto = true;
        var result = client.prompt().messages(history).tools(order,product).toolContext(context.getContext())
                .advisors(atlas.advisor).advisors(a -> a.param(
                    org.springframework.ai.session.advisor.SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY,t.hilo()))
                .call().chatResponse();
        check(result != null && verificar() && calls==batches.length && rounds==calls+1);
    }

    static void check(boolean condition) {
        if (!condition) throw new IllegalStateException("Invariante de 10B incumplida");
    }

    private static String category(ToolCall request) {
        return switch (request.name()) {
            case "detalle_pedido" -> "ORDER";
            case "precio_producto" -> "PRODUCT";
            default -> "OTHER";
        };
    }

    Map<String,Object> generate(Atlas10B atlas, Atlas10B.Turno t) {
        check(!cancelled && pending.isEmpty() && rounds < 4);
        int previous = rounds;
        var request = client.prompt().messages(history);
        if (pg!=null) request.tools(order, product).toolContext(context.getContext());
        request.advisors(AdvisorParams.toolCallingAdvisorAutoRegister(false));
        // Solo la primera ronda aporta el mensaje del usuario y recupera el historial.
        // Conservamos el contexto devuelto por el asesor sin volver a invocarlo.
        if (atlas != null && previous==0) {
            request.advisors(atlas.advisor).advisors(a -> a.param(
                    org.springframework.ai.session.advisor.SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, t.hilo()));
        }
        var response = request.call().chatResponse();
        check(rounds == previous + 1 && response != null);
        if (previous==0) {
            history.clear();
            history.addAll(primeraEntrada);
        }
        var assistant = response.getResult().getOutput();
        history.add(assistant);
        var requests = assistant.getToolCalls();
        String kind = "FINAL";
        if (!requests.isEmpty()) {
            if (requests.size() + calls > 3) kind = "TOOL_LIMIT";
            else {
                kind = "TOOLS";
                pending.addAll(requests);
            }
        }
        return Map.of("kind",kind,"calls",calls,"round",rounds,"pending",
                pending.stream().map(tool -> Map.of("ref",tool.id(),"category",category(tool))).toList());
    }

    Map<String,Object> validate(String ref) {
        var request = pending.getFirst();
        check(!cancelled && !authorized && request.id().equals(ref));
        String kind = category(request);
        var args = JSON.readTree(request.arguments());
        authorized = calls < 3 && args.isObject() && switch (kind) {
            case "ORDER" -> customer && args.size()==1 && pg.folio.equals(args.path("folio").asString(""));
            case "PRODUCT" -> args.size()==2 && pg.sku.equals(args.path("sku").asString(""))
                    && pg.pais.equals(args.path("pais").asString(""));
            default -> false;
        };
        return Map.of("ref",ref,"allowed",authorized,"category",kind);
    }

    void cancelar() {
        cancelled = true;
        authorized = false;
    }

    Map<String,Object> execute(int seq, String op, String ref) {
        check(!cancelled);
        if (seq == lastSeq) {
            check(lastResult != null && op.equals(lastOp) && ref.equals(lastRef));
            return lastResult;
        }
        check(seq > lastSeq);
        var request = pending.getFirst();
        check(authorized && request.id().equals(ref) && op.equals("EXECUTE_"+category(request))
                && calls < 3 && seen.add(ref));
        authorized = false;
        pending.removeFirst();
        calls++;
        var result = switch (op) {
            case "EXECUTE_ORDER" -> order.detallePedido(pg.folio,context);
            case "EXECUTE_PRODUCT" -> product.precioProducto(pg.sku,pg.pais,context);
            default -> throw new IllegalStateException("Operación no prevista");
        };
        if (scenario.equals("fallo") && result.estado().equals("ERROR")) throw new FalloSimulado();
        check(!cancelled && !Set.of("LIMITE","ERROR","SIN_CLIENTE").contains(result.estado()));
        answers.add(new ToolResponse(ref,request.name(),JSON.writeValueAsString(result)));
        if (pending.isEmpty()) {
            history.add(ToolResponseMessage.builder().responses(List.copyOf(answers)).build());
            answers.clear();
        }
        lastOp = op;
        lastRef = ref;
        lastSeq = seq;
        lastResult = Map.of("ref",ref,"result",result.estado().equals("ENCONTRADO") ? "OK" : "DENIED","calls",calls);
        return lastResult;
    }
}
