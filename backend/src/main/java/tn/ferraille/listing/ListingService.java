package tn.ferraille.listing;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.common.ApiException;
import tn.ferraille.common.Money;
import tn.ferraille.common.PageResponse;
import tn.ferraille.listing.ListingDtos.FitDto;
import tn.ferraille.listing.ListingDtos.ListingDetail;
import tn.ferraille.listing.ListingDtos.ListingRequest;
import tn.ferraille.listing.ListingDtos.ListingSummary;
import tn.ferraille.user.User;
import tn.ferraille.user.UserRepository;

import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class ListingService {

    private final ListingRepository listingRepository;
    private final UserRepository userRepository;
    private final org.springframework.context.ApplicationEventPublisher events;
    private final tn.ferraille.push.PushService push;
    private final java.util.Map<Long, java.time.Instant> lastContactNotice = new java.util.concurrent.ConcurrentHashMap<>();

    @Transactional(readOnly = true)
    public PageResponse<ListingSummary> search(ListingSpecifications.Filter filter, Pageable pageable) {
        Page<Listing> page = listingRepository.findAll(ListingSpecifications.search(filter), pageable);
        return PageResponse.of(page, ListingSummary::from);
    }

    /**
     * @param filter   les critères de recherche
     * @param since    la date minimale de publication, ou {@code null}
     * @param pageable la page et le tri
     * @return la page d'annonces
     */
    @Transactional(readOnly = true)
    public PageResponse<ListingSummary> search(ListingSpecifications.Filter filter, java.time.Instant since, Pageable pageable) {
        Page<Listing> page = listingRepository.findAll(ListingSpecifications.search(filter, since), pageable);
        return PageResponse.of(page, ListingSummary::from);
    }

    /**
     * Recherche triée de la plus récente à la plus ancienne. Sur la première page, quelques annonces
     * « À la une » tirées au hasard passent en tête, pour que les nouvelles annonces restent visibles.
     *
     * @param filter   les critères de recherche
     * @param since    la date minimale de publication, ou {@code null}
     * @param pageable la page demandée, sans tri
     * @return la page d'annonces
     */
    @Transactional(readOnly = true)
    public PageResponse<ListingSummary> searchRecent(ListingSpecifications.Filter filter, java.time.Instant since, Pageable pageable) {
        Pageable byDate = org.springframework.data.domain.PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("createdAt")));
        Page<Listing> page = listingRepository.findAll(ListingSpecifications.search(filter, since), byDate);
        PageResponse<ListingSummary> response = PageResponse.of(page, ListingSummary::from);
        if (page.getNumber() != 0) {
            return response;
        }
        org.springframework.data.jpa.domain.Specification<Listing> featuredSpec = ListingSpecifications.search(filter, since)
                .and((root, query, cb) -> cb.isTrue(root.get("featured")));
        java.util.List<ListingSummary> featured = listingRepository.findAll(featuredSpec,
                org.springframework.data.domain.PageRequest.of(0, 30)).getContent().stream().map(ListingSummary::from).toList();
        java.util.List<ListingSummary> content = FeaturedMix.mix(response.content(), featured, FeaturedMix.SLOTS,
                java.util.concurrent.ThreadLocalRandom.current(), ListingSummary::id);
        return new PageResponse<>(content, response.page(), response.size(), response.totalElements(), response.totalPages());
    }

    /**
     * Charge plusieurs annonces en ligne dans l'ordre demandé, par exemple les favoris d'un visiteur.
     *
     * @param ids les identifiants des annonces, 60 au maximum
     * @return les annonces encore en ligne, dans l'ordre des identifiants
     */
    @Transactional(readOnly = true)
    public java.util.List<ListingSummary> byIds(java.util.List<Long> ids) {
        java.util.List<Long> wanted = ids.stream().distinct().limit(60).toList();
        java.util.Map<Long, Listing> found = new java.util.HashMap<>();
        listingRepository.findAllById(wanted).forEach(l -> found.put(l.getId(), l));
        return wanted.stream().map(found::get)
                .filter(l -> l != null && l.getStatus() == ListingStatus.ACTIVE)
                .map(ListingSummary::from).toList();
    }

    @Transactional
    public ListingDetail get(Long id) {
        return get(id, null, null);
    }

    /**
     * Renvoie le détail d'une annonce et compte la vue, sauf quand c'est le vendeur ou un admin qui la regarde.
     *
     * @param id       identifiant de l'annonce
     * @param viewerId utilisateur connecté, ou {@code null}
     * @param role     rôle de l'utilisateur connecté, ou {@code null}
     * @return détail de l'annonce
     */
    @Transactional
    public ListingDetail get(Long id, Long viewerId, String role) {
        Listing listing = require(id);
        if (listing.getStatus() == ListingStatus.ARCHIVED) {
            throw ApiException.notFound("Annonce introuvable");
        }
        if (countsAsView(listing.getSeller().getId(), viewerId, role)) {
            listingRepository.incrementViews(id);
        }
        long count = listingRepository.countBySellerIdAndStatus(listing.getSeller().getId(), ListingStatus.ACTIVE);
        return ListingDetail.from(listing, count);
    }

    static boolean countsAsView(Long sellerId, Long viewerId, String role) {
        if (role != null && role.toUpperCase(java.util.Locale.ROOT).contains("ADMIN")) {
            return false;
        }
        return viewerId == null || !viewerId.equals(sellerId);
    }

    @Transactional(readOnly = true)
    public PageResponse<ListingSummary> mine(Long sellerId, Pageable pageable) {
        return PageResponse.of(
                listingRepository.findBySellerIdAndStatusNotOrderByCreatedAtDesc(sellerId, ListingStatus.ARCHIVED, pageable),
                ListingSummary::from);
    }

    @Transactional
    public ListingDetail create(Long sellerId, ListingRequest request) {
        User seller = userRepository.findById(sellerId).orElseThrow(() -> ApiException.notFound("Utilisateur introuvable"));
        if (!seller.hasContact()) {
            throw ApiException.badRequest("Ajoute ton numéro WhatsApp ou de téléphone pour que les acheteurs puissent te contacter");
        }
        java.math.BigDecimal normalizedPrice = request.price() == null || request.price().compareTo(new java.math.BigDecimal("5")) < 0
                ? null : Money.of(request.price());
        if (listingRepository.countRecentDuplicates(sellerId, request.title().trim(), normalizedPrice,
                java.time.Instant.now().minus(java.time.Duration.ofHours(24))) > 0) {
            throw ApiException.conflict("Tu as déjà publié cette annonce aujourd'hui. Modifie-la plutôt que de la republier.");
        }
        Listing listing = new Listing();
        listing.setSeller(seller);
        apply(listing, request);
        listingRepository.save(listing);
        events.publishEvent(new ListingPublished(listing.getId()));
        return ListingDetail.from(listing, 0);
    }

    @Transactional
    public java.util.List<ListingDetail> createBulk(Long sellerId, java.util.List<ListingRequest> requests) {
        return requests.stream().map(r -> create(sellerId, r)).toList();
    }

    @Transactional
    public ListingDetail update(Long sellerId, Long id, ListingRequest request) {
        Listing listing = requireOwned(sellerId, id);
        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw ApiException.conflict("Cette annonce ne peut plus être modifiée");
        }
        apply(listing, request);
        return ListingDetail.from(listing, 0);
    }

    /**
     * Remplace les photos d'une annonce en ligne : ajout, retrait ou nouvel ordre.
     *
     * @param actorId l'utilisateur qui fait la modification
     * @param admin   {@code true} si l'utilisateur est administrateur et peut modifier toute annonce
     * @param id      l'annonce
     * @param photos  les chemins des photos déjà envoyées, dans l'ordre d'affichage
     * @return l'annonce mise à jour
     */
    @Transactional
    public ListingDetail updatePhotos(Long actorId, boolean admin, Long id, java.util.List<String> photos) {
        Listing listing = admin ? require(id) : requireOwned(actorId, id);
        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw ApiException.conflict("Cette annonce ne peut plus être modifiée");
        }
        java.util.List<String> clean = photos.stream().map(String::trim).distinct().toList();
        if (clean.isEmpty() || clean.size() > 8
                || clean.stream().anyMatch(p -> !p.startsWith("/uploads/") || p.contains(".."))) {
            throw ApiException.badRequest("Photos invalides");
        }
        listing.setPhotos(new ArrayList<>(clean));
        return ListingDetail.from(listing, 0);
    }

    @Transactional
    public void archive(Long sellerId, Long id) {
        Listing listing = requireOwned(sellerId, id);
        if (listing.getStatus() == ListingStatus.RESERVED) {
            throw ApiException.conflict("Une commande est en cours sur cette annonce");
        }
        listing.setStatus(ListingStatus.ARCHIVED);
    }

    @Transactional
    public void markSold(Long sellerId, Long id, Boolean viaFerraille) {
        Listing listing = requireOwned(sellerId, id);
        if (listing.getStatus() == ListingStatus.ARCHIVED) {
            throw ApiException.conflict("Cette annonce a été retirée");
        }
        listing.setStatus(ListingStatus.SOLD);
        listing.setFeatured(false);
        listing.setSoldAt(java.time.Instant.now());
        listing.setSoldViaFerraille(viaFerraille);
    }

    @Transactional
    public boolean isSeller(Long listingId, Long userId) {
        return listingRepository.findById(listingId).map(l -> l.getSeller().getId().equals(userId)).orElse(false);
    }

    /**
     * Compte un clic sur « Contacter » et prévient le vendeur, au plus une fois toutes les 6 heures par annonce.
     *
     * @param id identifiant de l'annonce
     */
    @Transactional
    public void recordContact(Long id) {
        listingRepository.findById(id).ifPresent(listing -> {
            listingRepository.incrementContactClicks(id);
            if (shouldNotifyContact(lastContactNotice.get(id), java.time.Instant.now())) {
                lastContactNotice.put(id, java.time.Instant.now());
                push.notifyUser(listing.getSeller().getId(), "👀 Un acheteur s'intéresse à ta pièce",
                        "Quelqu'un vient de cliquer sur « Contacter » pour « " + listing.getTitle()
                                + " ». Il va sûrement t'appeler ou t'écrire sur WhatsApp, garde ton téléphone près de toi.",
                        "/piece/" + id);
            }
        });
    }

    /**
     * Indique s'il faut prévenir le vendeur d'un nouveau contact.
     *
     * @param lastNotice date du dernier avertissement pour cette annonce, ou null
     * @param now        instant présent
     * @return vrai si aucun avertissement n'a été envoyé depuis 6 heures
     */
    static boolean shouldNotifyContact(java.time.Instant lastNotice, java.time.Instant now) {
        return lastNotice == null || lastNotice.isBefore(now.minus(java.time.Duration.ofHours(6)));
    }

    public Listing require(Long id) {
        return listingRepository.findById(id).orElseThrow(() -> ApiException.notFound("Annonce introuvable"));
    }

    private Listing requireOwned(Long sellerId, Long id) {
        Listing listing = require(id);
        if (!listing.getSeller().getId().equals(sellerId)) {
            throw ApiException.forbidden("Cette annonce ne t'appartient pas");
        }
        return listing;
    }

    private void apply(Listing listing, ListingRequest r) {
        int maxYear = java.time.Year.now().getValue() + 1;
        for (FitDto fit : r.fits()) {
            if ((fit.yearFrom() != null && fit.yearFrom() > maxYear) || (fit.yearTo() != null && fit.yearTo() > maxYear)) {
                throw ApiException.badRequest("Année invalide pour " + fit.make() + " " + fit.model() + " : laisse vide si la pièce va sur toutes les années");
            }
            if (fit.yearFrom() != null && fit.yearTo() != null && fit.yearFrom() > fit.yearTo()) {
                throw ApiException.badRequest("Années de compatibilité invalides pour " + fit.make() + " " + fit.model());
            }
        }
        TitlePrice.Result split = TitlePrice.split(ListingCleanup.withoutPhones(r.title()));
        java.math.BigDecimal given = ListingCleanup.isPlaceholderPrice(r.price()) ? null : r.price();
        java.math.BigDecimal price = given == null || given.compareTo(new java.math.BigDecimal("5")) < 0 ? split.price() : given;
        listing.setTitle(split.title());
        listing.setDescription(ListingCleanup.withoutPhones(r.description()));
        listing.setCategory(r.category());
        listing.setCondition(r.condition());
        listing.setPrice(price == null ? null : Money.of(price));
        listing.setNegotiable(r.negotiable());
        listing.setDelivery(r.delivery());
        listing.setWarranty(r.warranty());
        listing.setCity(r.city().trim());
        listing.setOemReference(r.oemReference());
        listing.setPhotos(new ArrayList<>(r.photos()));
        listing.setFits(new ArrayList<>(r.fits().stream().map(FitDto::toEntity).toList()));
    }
}
