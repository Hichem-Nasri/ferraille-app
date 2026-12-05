package tn.ferraille.match;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.message.MessageService;
import tn.ferraille.push.PushService;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Propose à l'acheteur les vendeurs susceptibles d'avoir sa pièce, pour qu'il les contacte lui-même.
 */
@Service
public class SellerMatchService {

    private static final int MAX_SELLERS = 6;
    private static final Set<String> CHANNELS = Set.of("whatsapp", "appel");

    /**
     * Vendeur proposé pour une demande.
     *
     * @param sellerId  identifiant du vendeur
     * @param name      nom de la boutique ou du vendeur
     * @param city      ville du vendeur
     * @param verified  vendeur vérifié
     * @param whatsapp  numéro WhatsApp
     * @param phone     numéro de téléphone
     * @param matching  annonces en ligne pour la marque demandée
     * @param listings  annonces en ligne au total
     */
    public record SuggestedSeller(Long sellerId, String name, String city, boolean verified, String whatsapp,
                                  String phone, int matching, int listings) {
    }

    private final JdbcTemplate jdbc;
    private final PushService push;

    public SellerMatchService(JdbcTemplate jdbc, PushService push) {
        this.jdbc = jdbc;
        this.push = push;
    }

    /**
     * Liste les vendeurs à contacter pour une demande : d'abord ceux qui ont des annonces de la marque,
     * puis ceux qui déclarent la marque, puis les professionnels.
     *
     * @param requestId identifiant de la demande
     * @return au plus six vendeurs joignables
     */
    @Transactional(readOnly = true)
    public List<SuggestedSeller> sellersFor(Long requestId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select user_id, make from part_requests where id = ?", requestId);
        if (rows.isEmpty()) {
            return List.of();
        }
        Long requesterId = ((Number) rows.get(0).get("user_id")).longValue();
        String make = ((String) rows.get(0).get("make")).toLowerCase(Locale.ROOT).trim();
        return jdbc.query("""
                select * from (
                  select u.id, coalesce(nullif(u.shop_name, ''), u.full_name) as name, u.city, u.verified,
                         nullif(u.whatsapp, '') as whatsapp, nullif(u.phone, '') as phone, u.seller_type,
                         (select count(distinct l.id) from listings l join listing_fits f on f.listing_id = l.id
                          where l.seller_id = u.id and l.status = 'ACTIVE' and lower(f.make) = ?) as matching,
                         (select count(*) from listings l where l.seller_id = u.id and l.status = 'ACTIVE') as listings,
                         lower(coalesce(u.makes, '')) like ? as declares
                  from users u
                  where u.role <> 'ADMIN' and u.id <> ?
                    and coalesce(u.email, '') not like '%@demo.ferraille.tn'
                    and u.full_name <> 'Compte supprimé'
                    and (coalesce(u.whatsapp, '') <> '' or coalesce(u.phone, '') <> '')
                ) s
                where s.matching > 0 or s.declares or s.seller_type = 'PRO'
                order by s.matching desc, s.declares desc, (s.seller_type = 'PRO') desc, s.listings desc
                limit ?""",
                (rs, i) -> new SuggestedSeller(rs.getLong("id"), rs.getString("name"), rs.getString("city"),
                        rs.getBoolean("verified"), rs.getString("whatsapp"), rs.getString("phone"),
                        rs.getInt("matching"), rs.getInt("listings")),
                make, "%" + make + "%", requesterId, MAX_SELLERS);
    }

    /**
     * Enregistre qu'un acheteur a contacté un vendeur pour une demande et prévient le vendeur
     * au premier contact.
     *
     * @param requestId identifiant de la demande
     * @param sellerId  identifiant du vendeur contacté
     * @param channel   canal utilisé (whatsapp ou appel)
     * @param source    source de la visite de l'acheteur
     * @param test      contact fait par l'équipe, exclu des statistiques
     */
    @Transactional
    public void recordContact(Long requestId, Long sellerId, String channel, String source, boolean test) {
        String clean = channel == null ? "whatsapp" : channel.toLowerCase(Locale.ROOT);
        if (!CHANNELS.contains(clean)) {
            clean = "whatsapp";
        }
        List<Map<String, Object>> request = jdbc.queryForList(
                "select make, model, description from part_requests where id = ?", requestId);
        Integer seller = jdbc.queryForObject("select count(*) from users where id = ?", Integer.class, sellerId);
        if (request.isEmpty() || seller == null || seller == 0) {
            return;
        }
        Integer before = jdbc.queryForObject(
                "select count(*) from seller_contacts where request_id = ? and seller_id = ?",
                Integer.class, requestId, sellerId);
        jdbc.update("insert into seller_contacts (request_id, seller_id, channel, source, is_test) values (?, ?, ?, ?, ?)",
                requestId, sellerId, clean, MessageService.cleanSource(source), test);
        if (!test && before != null && before == 0) {
            Map<String, Object> r = request.get(0);
            push.notifyUser(sellerId, "📞 Un client va te contacter",
                    r.get("make") + " " + r.get("model") + " : " + r.get("description"), "/messages");
        }
    }
}
