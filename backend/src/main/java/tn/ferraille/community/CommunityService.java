package tn.ferraille.community;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.common.ApiException;
import tn.ferraille.common.PageResponse;
import tn.ferraille.community.CommunityDtos.CasseCard;
import tn.ferraille.community.CommunityDtos.PartRequestCreate;
import tn.ferraille.community.CommunityDtos.PartRequestView;
import tn.ferraille.community.CommunityDtos.ReviewCreate;
import tn.ferraille.community.CommunityDtos.ReviewView;
import tn.ferraille.community.CommunityDtos.SavedSearchCreate;
import tn.ferraille.community.CommunityDtos.SavedSearchView;
import tn.ferraille.community.CommunityDtos.SellerProfile;
import tn.ferraille.listing.Listing;
import tn.ferraille.listing.ListingRepository;
import tn.ferraille.listing.ListingSpecifications;
import tn.ferraille.listing.ListingStatus;
import tn.ferraille.user.SellerType;
import tn.ferraille.user.User;
import tn.ferraille.user.UserRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CommunityService {

    private static final int MAX_OPEN_REQUESTS = 10;
    private static final int MAX_SAVED_SEARCHES = 10;

    private final PartRequestRepository requestRepository;
    private final ReviewRepository reviewRepository;
    private final SavedSearchRepository savedSearchRepository;
    private final UserRepository userRepository;
    private final ListingRepository listingRepository;
    private final EntityManager em;

    @Transactional(readOnly = true)
    public PageResponse<PartRequestView> openRequests(String make, String model, String city, Long viewerId, Pageable pageable) {
        StringBuilder where = new StringBuilder(" from PartRequest r where r.status = :status");
        Map<String, Object> params = new HashMap<>();
        params.put("status", PartRequest.Status.OPEN);
        if (notBlank(make)) {
            where.append(" and lower(r.make) = :make");
            params.put("make", make.trim().toLowerCase(Locale.ROOT));
        }
        if (notBlank(model)) {
            where.append(" and lower(r.model) = :model");
            params.put("model", model.trim().toLowerCase(Locale.ROOT));
        }
        if (notBlank(city)) {
            where.append(" and lower(r.city) = :city");
            params.put("city", city.trim().toLowerCase(Locale.ROOT));
        }
        var query = em.createQuery("select r" + where + " order by r.createdAt desc", PartRequest.class);
        var count = em.createQuery("select count(r)" + where, Long.class);
        params.forEach((k, v) -> {
            query.setParameter(k, v);
            count.setParameter(k, v);
        });
        List<PartRequest> rows = query.setFirstResult((int) pageable.getOffset()).setMaxResults(pageable.getPageSize()).getResultList();
        Page<PartRequest> page = new PageImpl<>(rows, pageable, count.getSingleResult());
        return PageResponse.of(page, r -> PartRequestView.from(r, viewerId));
    }

    @Transactional(readOnly = true)
    public List<PartRequestView> requestsForSeller(Long sellerId) {
        return requestRepository.findMatchingSeller(sellerId, PageRequest.of(0, 30)).stream()
                .map(r -> PartRequestView.from(r, sellerId)).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<PartRequestView> myRequests(Long userId) {
        java.util.Map<Long, String> tokens = new java.util.HashMap<>();
        for (Object row : em.createNativeQuery(
                        "select id, buyer_token from part_requests where user_id = :id and buyer_token is not null")
                .setParameter("id", userId).getResultList()) {
            Object[] cols = (Object[]) row;
            tokens.put(((Number) cols[0]).longValue(), (String) cols[1]);
        }
        return PageResponse.of(requestRepository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, 50)),
                r -> PartRequestView.from(r, userId).withFollowToken(tokens.get(r.getId())));
    }

    static String uploadedPhoto(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String clean = url.trim();
        return clean.matches("/uploads/[0-9]{4}-[0-9]{2}/[A-Za-z0-9-]{8,64}\\.(jpg|png|webp)") ? clean : null;
    }

    @Transactional
    public PartRequestView createRequest(Long userId, PartRequestCreate body) {
        User user = userRepository.findById(userId).orElseThrow(() -> ApiException.notFound("Utilisateur introuvable"));
        if (!user.hasContact()) {
            throw ApiException.badRequest("Ajoutez un numéro WhatsApp ou de téléphone dans votre profil pour que les casses puissent vous répondre.");
        }
        long open = requestRepository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, 100)).stream()
                .filter(r -> r.getStatus() == PartRequest.Status.OPEN).count();
        if (open >= MAX_OPEN_REQUESTS) {
            throw ApiException.badRequest("Vous avez déjà " + MAX_OPEN_REQUESTS + " demandes ouvertes. Fermez-en une d'abord.");
        }
        int maxYear = java.time.Year.now().getValue() + 1;
        if (body.year() != null && body.year() > maxYear) {
            throw ApiException.badRequest("Année invalide.");
        }
        PartRequest r = new PartRequest();
        r.setUser(user);
        r.setMake(body.make().trim());
        r.setModel(body.model().trim());
        r.setYear(body.year());
        r.setCategory(body.category());
        r.setDescription(body.description().trim());
        r.setCity(notBlank(body.city()) ? body.city().trim() : user.getCity());
        r.setPhotoUrl(uploadedPhoto(body.photoUrl()));
        r.setVin(tn.ferraille.vin.VinDecoder.normalize(body.vin()));
        PartRequest saved = requestRepository.saveAndFlush(r);
        String token = tn.ferraille.dispatch.BuyerFollow.newToken();
        em.createNativeQuery("update part_requests set buyer_token = :token where id = :id")
                .setParameter("token", token).setParameter("id", saved.getId()).executeUpdate();
        return PartRequestView.from(saved, userId).withFollowToken(token);
    }

    /**
     * Transforme une annonce qui est en fait une recherche en demande de pièce, puis retire l'annonce du catalogue.
     *
     * @param userId    utilisateur connecté
     * @param admin     vrai si l'utilisateur est administrateur
     * @param listingId annonce à transformer
     * @return la demande créée au nom de l'auteur de l'annonce
     */
    @Transactional
    public PartRequestView convertListing(Long userId, boolean admin, Long listingId) {
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> ApiException.notFound("Annonce introuvable"));
        if (!admin && !listing.getSeller().getId().equals(userId)) {
            throw ApiException.forbidden("Cette annonce n'est pas à toi");
        }
        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw ApiException.conflict("Cette annonce n'est plus en ligne");
        }
        String make = listing.getFits().isEmpty() ? null : listing.getFits().get(0).getMake();
        String model = listing.getFits().isEmpty() ? null : listing.getFits().get(0).getModel();
        Integer year = listing.getFits().isEmpty() ? null : listing.getFits().get(0).getYearFrom();
        String text = listing.getTitle().trim();
        String extra = listing.getDescription() == null ? "" : listing.getDescription().trim();
        if (!extra.isEmpty() && !extra.equalsIgnoreCase(text) && !extra.toLowerCase(Locale.ROOT).startsWith(text.toLowerCase(Locale.ROOT))) {
            text = text + " — " + extra;
        } else if (extra.length() > text.length()) {
            text = extra;
        }
        if (text.length() > 500) {
            text = text.substring(0, 500);
        }
        if (text.length() < 5) {
            text = text + " (pièce recherchée)";
        }
        String photo = listing.getPhotos().isEmpty() ? null : listing.getPhotos().get(0);
        PartRequestCreate body = new PartRequestCreate(notBlank(make) ? make : "Autre", notBlank(model) ? model : "Autre",
                year != null && year >= 1950 ? year : null, listing.getCategory(), text, listing.getCity(), photo, null);
        PartRequestView view = createRequest(listing.getSeller().getId(), body);
        listing.setStatus(ListingStatus.ARCHIVED);
        return view;
    }

    /**
     * Crée une demande de pièce sans compte : le visiteur laisse son nom et son WhatsApp,
     * un compte invité est réutilisé ou créé pour ce numéro.
     */
    @Transactional
    public PartRequestView createQuickRequest(CommunityDtos.QuickRequestCreate body) {
        String digits = body.whatsapp().replaceAll("\\D", "");
        if (digits.length() < 8) {
            throw ApiException.badRequest("Numéro WhatsApp invalide");
        }
        List<?> found = em.createNativeQuery("""
                        select id from users
                        where regexp_replace(coalesce(whatsapp, ''), '\\D', '', 'g') = :digits
                          and email is null and facebook_id is null and password_hash is null
                        order by id limit 1""")
                .setParameter("digits", digits)
                .getResultList();
        User user;
        if (found.isEmpty()) {
            user = new User();
            user.setFullName(body.name().trim());
            user.setWhatsapp(body.whatsapp().trim());
            user.setSellerType(SellerType.PARTICULIER);
            if (notBlank(body.city())) {
                user.setCity(body.city().trim());
            }
            user = userRepository.save(user);
        } else {
            user = userRepository.findById(((Number) found.get(0)).longValue())
                    .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable"));
            Number recent = (Number) em.createNativeQuery(
                            "select count(*) from part_requests where user_id = :id and created_at >= now() - interval '1 day'")
                    .setParameter("id", user.getId())
                    .getSingleResult();
            if (recent.longValue() >= 3) {
                throw ApiException.badRequest("Tu as déjà envoyé 3 demandes aujourd'hui. Réessaie demain.");
            }
        }
        return createRequest(user.getId(), new PartRequestCreate(body.make(), body.model(), body.year(),
                body.category(), body.description(), body.city(), body.photoUrl(), body.vin()));
    }

    @Transactional
    public void closeRequest(Long userId, boolean admin, Long id) {
        PartRequest r = requestRepository.findById(id).orElseThrow(() -> ApiException.notFound("Demande introuvable"));
        if (!admin && !r.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("Ce n'est pas votre demande.");
        }
        r.setStatus(PartRequest.Status.CLOSED);
    }

    @Transactional(readOnly = true)
    public SellerProfile sellerProfile(Long id) {
        return findSellerProfile(id).orElseThrow(() -> ApiException.notFound("Vendeur introuvable"));
    }

    @Transactional(readOnly = true)
    public java.util.Optional<SellerProfile> findSellerProfile(Long id) {
        return userRepository.findById(id)
                .filter(x -> x.getEmail() != null || x.getFacebookId() != null || x.hasContact())
                .map(this::toProfile);
    }

    private SellerProfile toProfile(User u) {
        Long id = u.getId();
        long count = listingRepository.countBySellerIdAndStatus(id, ListingStatus.ACTIVE);
        return new SellerProfile(u.getId(), u.getDisplayName(), u.getSellerType(), u.isVerified(), u.getCity(),
                u.getAddress(), u.getOpeningHours(), u.getBio(), u.getAvatarUrl(), u.getPhone(), u.getWhatsapp(),
                u.getFacebookUrl(), u.getCreatedAt(), count, round(reviewRepository.averageRating(id)),
                reviewRepository.countBySellerId(id), fastResponder(id), salesViaFerraille(id));
    }

    private long salesViaFerraille(Long sellerId) {
        Number n = (Number) em.createNativeQuery("""
                select count(distinct l.id) from listings l
                where l.seller_id = ?1 and (l.sold_via_ferraille
                    or exists (select 1 from conversations c where c.listing_id = l.id and c.status = 'SOLD' and c.sold_by in ('SELLER', 'BOTH') and not c.is_test))""")
                .setParameter(1, sellerId)
                .getSingleResult();
        return n == null ? 0 : n.longValue();
    }

    private boolean fastResponder(Long sellerId) {
        Object[] row = (Object[]) em.createNativeQuery("""
                select count(*) filter (where answer in ('YES', 'NO')), count(*)
                from request_dispatches
                where seller_id = ?1 and created_at > now() - make_interval(days => ?2)""")
                .setParameter(1, sellerId)
                .setParameter(2, tn.ferraille.dispatch.Responsiveness.WINDOW_DAYS)
                .getSingleResult();
        return tn.ferraille.dispatch.Responsiveness.fast(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
    }

    @Transactional(readOnly = true)
    public List<CasseCard> casses(String city) {
        String jpql = "select l.seller.id, count(l) from Listing l where l.status = :status and l.seller.sellerType = :pro"
                + (notBlank(city) ? " and lower(l.seller.city) = :city" : "")
                + " group by l.seller.id";
        var q = em.createQuery(jpql, Object[].class)
                .setParameter("status", ListingStatus.ACTIVE)
                .setParameter("pro", SellerType.PRO);
        if (notBlank(city)) {
            q.setParameter("city", city.trim().toLowerCase(Locale.ROOT));
        }
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : q.getResultList()) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        List<CasseCard> cards = new ArrayList<>();
        for (User u : userRepository.findAllById(counts.keySet())) {
            cards.add(new CasseCard(u.getId(), u.getDisplayName(), u.isVerified(), u.getCity(), u.getAddress(),
                    u.getOpeningHours(), u.getAvatarUrl(), u.getPhone(), u.getWhatsapp(), u.getFacebookUrl(),
                    counts.get(u.getId()), round(reviewRepository.averageRating(u.getId())),
                    reviewRepository.countBySellerId(u.getId())));
        }
        cards.sort((a, b) -> {
            if (a.verified() != b.verified()) {
                return a.verified() ? -1 : 1;
            }
            return Long.compare(b.listingsCount(), a.listingsCount());
        });
        return cards;
    }

    @Transactional(readOnly = true)
    public List<ReviewView> reviews(Long sellerId) {
        return reviewRepository.findTop20BySellerIdOrderByCreatedAtDesc(sellerId).stream().map(ReviewView::from).toList();
    }

    @Transactional
    public ReviewView review(Long authorId, Long sellerId, ReviewCreate body) {
        if (authorId.equals(sellerId)) {
            throw ApiException.badRequest("Vous ne pouvez pas vous noter vous-même.");
        }
        User seller = userRepository.findById(sellerId).orElseThrow(() -> ApiException.notFound("Vendeur introuvable"));
        User author = userRepository.findById(authorId).orElseThrow(() -> ApiException.notFound("Utilisateur introuvable"));
        Review r = reviewRepository.findBySellerIdAndAuthorId(sellerId, authorId).orElseGet(Review::new);
        r.setSeller(seller);
        r.setAuthor(author);
        r.setRating(body.rating());
        r.setComment(notBlank(body.comment()) ? body.comment().trim() : null);
        return ReviewView.from(reviewRepository.save(r));
    }

    @Transactional(readOnly = true)
    public List<SavedSearchView> savedSearches(Long userId) {
        return savedSearchRepository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public long totalNew(Long userId) {
        return savedSearchRepository.findByUserIdOrderByCreatedAtDesc(userId).stream().mapToLong(this::newCount).sum();
    }

    @Transactional
    public SavedSearchView saveSearch(Long userId, SavedSearchCreate body) {
        if (!notBlank(body.q()) && body.category() == null && !notBlank(body.make()) && !notBlank(body.model())) {
            throw ApiException.badRequest("Précisez au moins une pièce, une catégorie ou une marque.");
        }
        if (savedSearchRepository.countByUserId(userId) >= MAX_SAVED_SEARCHES) {
            throw ApiException.badRequest("Maximum " + MAX_SAVED_SEARCHES + " alertes. Supprimez-en une d'abord.");
        }
        User user = userRepository.findById(userId).orElseThrow(() -> ApiException.notFound("Utilisateur introuvable"));
        SavedSearch s = new SavedSearch();
        s.setUser(user);
        s.setQ(trim(body.q()));
        s.setCategory(body.category());
        s.setMake(trim(body.make()));
        s.setModel(trim(body.model()));
        s.setYear(body.year());
        s.setCity(trim(body.city()));
        s.setLabel(label(s));
        return view(savedSearchRepository.save(s));
    }

    @Transactional
    public void markSeen(Long userId, Long id) {
        SavedSearch s = owned(userId, id);
        s.setLastSeenAt(Instant.now());
    }

    @Transactional
    public void deleteSearch(Long userId, Long id) {
        savedSearchRepository.delete(owned(userId, id));
    }

    private SavedSearch owned(Long userId, Long id) {
        SavedSearch s = savedSearchRepository.findById(id).orElseThrow(() -> ApiException.notFound("Alerte introuvable"));
        if (!s.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("Ce n'est pas votre alerte.");
        }
        return s;
    }

    private SavedSearchView view(SavedSearch s) {
        return new SavedSearchView(s.getId(), s.getLabel(), s.getQ(), s.getCategory(), s.getMake(), s.getModel(),
                s.getYear(), s.getCity(), newCount(s), s.getCreatedAt());
    }

    private long newCount(SavedSearch s) {
        var filter = new ListingSpecifications.Filter(s.getQ(), s.getCategory(), null, s.getMake(), s.getModel(),
                s.getYear(), s.getCity(), null, null, null, null);
        Instant since = s.getLastSeenAt();
        Long ownerId = s.getUser().getId();
        Specification<Listing> spec = ListingSpecifications.search(filter)
                .and((root, query, cb) -> cb.greaterThan(root.get("createdAt"), since))
                .and((root, query, cb) -> cb.notEqual(root.get("seller").get("id"), ownerId));
        return listingRepository.count(spec);
    }

    private static String label(SavedSearch s) {
        List<String> parts = new ArrayList<>();
        if (s.getQ() != null) parts.add(s.getQ());
        if (s.getCategory() != null) parts.add(s.getCategory().label());
        if (s.getMake() != null) parts.add(s.getMake() + (s.getModel() != null ? " " + s.getModel() : ""));
        if (s.getYear() != null) parts.add(String.valueOf(s.getYear()));
        if (s.getCity() != null) parts.add(s.getCity());
        String label = String.join(" · ", parts);
        return label.length() > 120 ? label.substring(0, 120) : label;
    }

    private static Double round(Double v) {
        return v == null ? null : Math.round(v * 10) / 10.0;
    }

    private static String trim(String s) {
        return notBlank(s) ? s.trim() : null;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
