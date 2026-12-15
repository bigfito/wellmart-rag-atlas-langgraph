package cloud.bigfito.rag.evaluacion;

/** Identificador efímero común a las dos JVM de RF-41. Nunca identifica al cliente ni al clúster. */
record Corrida10G(String ejecucion, String banco, String motor, String fase) {
    static Corrida10G actual(String fase) {
        String id = System.getenv("OLA10_RF41_ID");
        if (id == null) return null;
        String banco = System.getenv("OLA10_RF41_BANCO");
        String motor = System.getenv("WELLMART_ORQUESTACION_MOTOR");
        if (!id.matches("[0-9a-f]{32}") || banco == null || !banco.matches("[0-9a-f]{64}")
                || !"langgraph".equals(motor) || !fase.equals(System.getProperty("evaluacion.modo"))) {
            throw new IllegalStateException("Procedencia de RF-41 incompatible");
        }
        return new Corrida10G(id, banco, motor, fase);
    }
}
