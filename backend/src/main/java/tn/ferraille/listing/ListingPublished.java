package tn.ferraille.listing;

/**
 * Événement émis après la publication d'une nouvelle annonce.
 *
 * @param listingId annonce publiée
 */
public record ListingPublished(Long listingId) {
}
