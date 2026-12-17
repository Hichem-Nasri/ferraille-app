package tn.ferraille.vin;

import java.time.Year;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Lecture hors ligne d'un numéro VIN (numéro de châssis à 17 caractères) :
 * marque d'après le code constructeur et année probable d'après le 10e caractère.
 */
public final class VinDecoder {

    /**
     * Résultat de la lecture.
     *
     * @param vin   le VIN nettoyé, en majuscules
     * @param make  la marque reconnue, ou {@code null}
     * @param year  l'année probable, ou {@code null}
     */
    public record Decoded(String vin, String make, Integer year) {
    }

    private static final Map<String, String> WMI = new LinkedHashMap<>();
    private static final String YEAR_CODES = "ABCDEFGHJKLMNPRSTVWXY123456789";

    static {
        put("Peugeot", "VF3", "VR3", "VSA");
        put("Citroën", "VF7", "VR7");
        put("Renault", "VF1", "VF6", "VF8", "8A1");
        put("Dacia", "UU1", "UU6", "VGA");
        put("Volkswagen", "WVW", "WV1", "WV2", "WVG", "3VW", "9BW", "AAV");
        put("Seat", "VSS");
        put("Skoda", "TMB");
        put("Kia", "KNA", "KNE", "KNH", "KNC", "KND", "U5Y", "U6Y");
        put("Hyundai", "KMH", "KMF", "KM8", "TMA", "MAL", "NLH");
        put("Fiat", "ZFA", "ZFC", "ZFF", "9BD", "NM4");
        put("Toyota", "JTD", "JTE", "JTN", "JTM", "JTH", "SB1", "NMT", "VNK", "MR0", "AHT");
        put("Ford", "WF0", "WF1", "1FA", "1FM", "1FT", "MAJ", "NM0");
        put("Opel", "W0L", "W0V");
        put("Nissan", "VSK", "SJN", "JN1", "JN8", "MDH", "VWA");
        put("Suzuki", "JSA", "JS2", "JS3", "TSM", "MA3");
        put("Chery", "LVV");
        put("Isuzu", "JAA", "MPA", "JAL");
        put("Mitsubishi", "JMB", "JMY", "JA3", "JA4", "MMB", "MMT", "XMC");
        put("Mercedes", "WDB", "WDD", "WDC", "WDF", "W1K", "W1N", "W1V");
        put("BMW", "WBA", "WBS", "WBX", "WBY", "4US");
        put("Audi", "WAU", "WUA", "TRU");
        put("Chevrolet", "KL1", "KLA", "KL7", "1G1");
        put("Mazda", "JMZ", "JM1", "JM3");
        put("Honda", "JHM", "SHH", "SHS");
        put("Geely", "LB3", "L6T");
        put("Haval", "LGW");
        put("Mahindra", "MA1");
    }

    private VinDecoder() {
    }

    private static void put(String make, String... codes) {
        for (String c : codes) {
            WMI.put(c, make);
        }
    }

    /**
     * Nettoie et vérifie un VIN saisi.
     *
     * @param raw le texte saisi, avec d'éventuels espaces ou tirets
     * @return le VIN en majuscules, ou {@code null} s'il n'a pas la forme d'un VIN
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String vin = raw.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        return vin.matches("[A-HJ-NPR-Z0-9]{17}") ? vin : null;
    }

    /**
     * Lit un VIN.
     *
     * @param raw     le VIN saisi
     * @param current l'année en cours, pour choisir entre deux cycles de 30 ans
     * @return la lecture, ou {@code null} si le VIN est invalide
     */
    public static Decoded decode(String raw, int current) {
        String vin = normalize(raw);
        if (vin == null) {
            return null;
        }
        String make = WMI.get(vin.substring(0, 3));
        return new Decoded(vin, make, year(vin.charAt(9), current));
    }

    /**
     * Lit un VIN avec l'année en cours.
     *
     * @param raw le VIN saisi
     * @return la lecture, ou {@code null} si le VIN est invalide
     */
    public static Decoded decode(String raw) {
        return decode(raw, Year.now().getValue());
    }

    static Integer year(char code, int current) {
        int index = YEAR_CODES.indexOf(code);
        if (index < 0) {
            return null;
        }
        int recent = 2010 + index;
        return recent <= current + 1 ? recent : recent - 30;
    }
}
