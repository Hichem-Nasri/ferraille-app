package tn.ferraille.vin;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Lecture d'un VIN : décodage hors ligne complété, quand c'est possible, par la base publique et gratuite
 * de la NHTSA, qui connaît le modèle de nombreux véhicules.
 */
@Service
public class VinService {

    /**
     * Informations tirées d'un VIN.
     *
     * @param vin   le VIN nettoyé
     * @param make  la marque, ou {@code null}
     * @param model le modèle, ou {@code null}
     * @param year  l'année probable, ou {@code null}
     */
    public record VinInfo(String vin, String make, String model, Integer year) {
    }

    private static final Logger log = LoggerFactory.getLogger(VinService.class);

    private final RestClient nhtsa;
    private final Map<String, VinInfo> cache = new ConcurrentHashMap<>();

    public VinService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(3).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(5).toMillis());
        this.nhtsa = RestClient.builder().requestFactory(factory).baseUrl("https://vpic.nhtsa.dot.gov/api").build();
    }

    /**
     * Lit un VIN.
     *
     * @param raw le VIN saisi
     * @return les informations trouvées, ou {@code null} si le VIN est invalide
     */
    public VinInfo lookup(String raw) {
        VinDecoder.Decoded d = VinDecoder.decode(raw);
        if (d == null) {
            return null;
        }
        VinInfo cached = cache.get(d.vin());
        if (cached != null) {
            return cached;
        }
        String make = d.make();
        String model = null;
        Integer year = d.year();
        try {
            JsonNode r = nhtsa.get().uri("/vehicles/DecodeVinValues/{vin}?format=json", d.vin())
                    .retrieve().body(JsonNode.class);
            JsonNode row = r == null ? null : r.path("Results").path(0);
            String nYear = row == null ? null : text(row, "ModelYear");
            boolean otherCycle = nYear != null && nYear.matches("(19|20)\\d{2}") && year != null
                    && Math.abs(Integer.parseInt(nYear) - year) >= 25;
            if (row != null && !row.isMissingNode() && !otherCycle) {
                String nMake = text(row, "Make");
                String nModel = text(row, "Model");
                if (make == null && nMake != null) {
                    make = capitalize(nMake);
                }
                if (nModel != null && (nMake == null || make == null || make.equalsIgnoreCase(nMake)
                        || make.startsWith(capitalize(nMake)))) {
                    model = nModel;
                }
                if (nYear != null && nYear.matches("(19|20)\\d{2}")) {
                    year = Integer.valueOf(nYear);
                }
            }
        } catch (RestClientException e) {
            log.info("VIN : base NHTSA indisponible ({})", e.getMessage());
        }
        VinInfo info = new VinInfo(d.vin(), make, model, year);
        if (cache.size() > 2000) {
            cache.clear();
        }
        cache.put(d.vin(), info);
        return info;
    }

    private static String text(JsonNode row, String field) {
        String v = row.path(field).asText("").trim();
        return v.isEmpty() || "0".equals(v) ? null : v;
    }

    private static String capitalize(String s) {
        String lower = s.toLowerCase(java.util.Locale.ROOT);
        return lower.length() <= 3 ? s.toUpperCase(java.util.Locale.ROOT) : Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }
}
