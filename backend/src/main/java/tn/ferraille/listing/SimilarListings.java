package tn.ferraille.listing;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.listing.ListingDtos.ListingSummary;

import java.util.List;

/**
 * Trouve les pièces les plus proches d'une annonce : même véhicule, même marque, même catégorie.
 */
@Service
@RequiredArgsConstructor
public class SimilarListings {

    /**
     * Nombre maximal de pièces renvoyées.
     */
    static final int MAX = 12;

    private final JdbcTemplate jdbc;
    private final ListingService listingService;

    /**
     * Les pièces actives qui ressemblent le plus à l'annonce, les plus proches d'abord, en préférant les autres
     * vendeurs puis les plus récentes à proximité égale.
     *
     * @param listingId annonce de référence
     * @param limit     nombre voulu, au plus {@value #MAX}
     * @return les pièces similaires, sans l'annonce elle-même
     */
    @Transactional(readOnly = true)
    public List<ListingSummary> of(Long listingId, int limit) {
        int size = Math.min(Math.max(limit, 1), MAX);
        List<Long> ids = jdbc.queryForList("""
                with me as (select id, category, seller_id from listings where id = ?),
                     mf as (select distinct lower(trim(make)) mk, lower(trim(model)) md from listing_fits where listing_id = ?),
                     scored as (
                       select l.id, l.seller_id, l.created_at,
                              case when exists (select 1 from listing_fits f join mf on lower(trim(f.make)) = mf.mk
                                                and lower(trim(f.model)) = mf.md where f.listing_id = l.id) then 4 else 0 end
                            + case when exists (select 1 from listing_fits f join mf on lower(trim(f.make)) = mf.mk
                                                where f.listing_id = l.id) then 2 else 0 end
                            + case when l.category = me.category and l.category <> 'AUTRE' then 3 else 0 end as score
                       from listings l cross join me
                       where l.status = 'ACTIVE' and l.id <> me.id)
                select s.id from scored s cross join me
                where s.score >= 3
                order by s.score desc, (s.seller_id <> me.seller_id) desc, s.created_at desc
                limit ?""", Long.class, listingId, listingId, size);
        return listingService.byIds(ids);
    }
}
