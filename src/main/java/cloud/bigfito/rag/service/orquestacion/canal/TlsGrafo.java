package cloud.bigfito.rag.service.orquestacion.canal;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.List;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

/** Construye el contexto del cliente con una sola identidad y la CA privada del entorno. */
public final class TlsGrafo {
    private TlsGrafo() {}

    /** El llamador aporta los materiales en memoria y conserva la responsabilidad de borrar la clave. */
    public static SSLContext crear(KeyStore identidad, char[] clave, X509Certificate autoridad) {
        try {
            if (identidad == null || autoridad == null || autoridad.getBasicConstraints() < 0
                    || identidad.size() != 1) throw new FalloCanal("AUTH");
            autoridad.checkValidity();
            String alias = identidad.aliases().nextElement();
            if (!identidad.isKeyEntry(alias) || !(identidad.getCertificate(alias) instanceof X509Certificate cliente))
                throw new FalloCanal("AUTH");
            cliente.checkValidity();
            var usos = cliente.getExtendedKeyUsage();
            var nombres = cliente.getSubjectAlternativeNames();
            if (usos == null || !usos.contains("1.3.6.1.5.5.7.3.2") || nombres == null
                    || !nombres.contains(List.of(6, "urn:wellmart:orquestacion:java")))
                throw new FalloCanal("AUTH");

            var confianza = KeyStore.getInstance("PKCS12");
            confianza.load(null, null);
            confianza.setCertificateEntry("ca", autoridad);
            var tm = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tm.init(confianza);
            var km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            km.init(identidad, clave);
            var contexto = SSLContext.getInstance("TLS");
            contexto.init(km.getKeyManagers(), tm.getTrustManagers(), null);
            return contexto;
        } catch (GeneralSecurityException | IOException e) {
            throw new FalloCanal("AUTH");
        }
    }
}
