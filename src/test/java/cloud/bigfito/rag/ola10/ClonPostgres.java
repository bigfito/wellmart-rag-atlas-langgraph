package cloud.bigfito.rag.ola10;

import cloud.bigfito.rag.repository.copiloto.herramientas.CopilotoPedidoRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Acceso al clon del ensayo. Rechaza configuraciones incompletas antes de abrir JDBC. */
final class ClonPostgres {
    private static final String DB = "wellmart_ola10";
    private static final String USER = "wellmart_copilot";
    final CopilotoPedidoRepository pedidos;
    final JdbcClient jdbc;
    final String folio;
    final long cliente;
    final long otroCliente;
    final String sku;
    final String pais;

    static String url(String port, String database, String user) {
        if (!"55432".equals(port) || !DB.equals(database) || !USER.equals(user)) {
            throw new IllegalArgumentException("Destino PostgreSQL fuera del ensayo");
        }
        return "jdbc:postgresql://127.0.0.1:" + port + "/" + database;
    }

    static void confirmar(boolean correcto) {
        if (!correcto) throw new IllegalStateException("Fallo de aislamiento o integridad PG3");
    }

    ClonPostgres() {
        String url = url(System.getenv("POSTGRES_PORT"), System.getenv("POSTGRES_DB"),
                System.getenv("POSTGRES_COPILOT_USER"));
        var source = new DriverManagerDataSource(url, USER, System.getenv("POSTGRES_COPILOT_PASSWORD"));
        var db = JdbcClient.create(source);
        jdbc = db;
        confirmar(db.sql("""
                SELECT current_user='wellmart_copilot' AND current_database()='wellmart_ola10'
                  AND shobj_description(oid,'pg_database')='wellmart-roc-ola10'
                  AND current_setting('transaction_read_only')='on'
                  AND current_setting('server_version_num')::int/10000=18
                  AND NOT has_schema_privilege('retail','CREATE')
                FROM pg_database WHERE datname=current_database()
                """).query(Boolean.class).single());
        confirmar(db.sql("""
                SELECT count(*) FILTER (WHERE relkind='v')=6
                  AND count(*) FILTER (WHERE relkind='r')=12
                  AND bool_and((relkind='v')=has_table_privilege(oid,'SELECT'))
                  AND NOT bool_or(has_table_privilege(oid,'INSERT,UPDATE,DELETE,TRUNCATE'))
                FROM pg_class WHERE relnamespace='retail'::regnamespace AND relkind IN ('r','v')
                """).query(Boolean.class).single());
        for (String view : "cliente orden_resumen detalle_orden pago devolucion precio_producto".split(" ")) {
            confirmar(db.sql("SELECT count(*) FROM retail.v_" + view).query(Long.class).single() > 0);
        }
        var pedido = db.sql("""
                SELECT cliente_id,numero_orden FROM retail.v_orden_resumen
                WHERE cliente_id IS NOT NULL ORDER BY orden_id LIMIT 1
                """).query().singleRow();
        cliente = ((Number) pedido.get("cliente_id")).longValue();
        folio = (String) pedido.get("numero_orden");
        otroCliente = db.sql("SELECT min(cliente_id) FROM retail.v_cliente WHERE cliente_id<>?")
                .param(cliente).query(Long.class).single();
        var producto = db.sql("SELECT sku,pais FROM retail.v_precio_producto ORDER BY sku,pais LIMIT 1")
                .query().singleRow();
        sku = (String) producto.get("sku");
        pais = (String) producto.get("pais");
        pedidos = new CopilotoPedidoRepository(db);
    }

    /** Comprueba la selección previa al acceso y los filtros reales del repositorio. */
    public static void main(String[] args) {
        for (String port : new String[]{null, "5432"}) {
            try {
                url(port, DB, USER);
                throw new IllegalStateException("Se aceptó el puerto de origen");
            } catch (IllegalArgumentException esperado) {
                // Rechazo anterior a la apertura de conexión.
            }
        }
        var pg = new ClonPostgres();
        confirmar(pg.pedidos.pedidoPorFolio(pg.folio, pg.cliente).isPresent());
        confirmar(pg.pedidos.pedidoPorFolio(pg.folio, pg.otroCliente).isEmpty());
        confirmar(pg.pedidos.precioPorSkuYPais(pg.sku, pg.pais).isPresent());
        System.out.println("PG3 OK: seis vistas, tablas restringidas, pedido propio/ajeno y precio.");
    }
}
