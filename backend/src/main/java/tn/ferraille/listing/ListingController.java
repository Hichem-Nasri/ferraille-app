package tn.ferraille.listing;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.common.PageResponse;
import tn.ferraille.listing.ListingDtos.ListingDetail;
import tn.ferraille.listing.ListingDtos.ListingRequest;
import tn.ferraille.listing.ListingDtos.ListingSummary;
import tn.ferraille.security.AuthenticatedUser;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/listings")
@RequiredArgsConstructor
public class ListingController {

    private final ListingService listingService;
    private final SimilarListings similarListings;
    private final tn.ferraille.message.MessageService messageService;

    @GetMapping
    public PageResponse<ListingSummary> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) PartCondition condition,
            @RequestParam(required = false) String make,
            @RequestParam(required = false) String model,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Boolean proOnly,
            @RequestParam(required = false) Long sellerId,
            @RequestParam(required = false) Integer days,
            @RequestParam(defaultValue = "recent") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var filter = new ListingSpecifications.Filter(q, category, condition, make, model, year, city, minPrice, maxPrice, proOnly, sellerId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        java.time.Instant since = ListingSpecifications.since(days, java.time.Instant.now());
        return switch (sort) {
            case "price_asc" -> listingService.search(filter, since, PageRequest.of(safePage, safeSize, Sort.by(Sort.Order.asc("price").nullsLast())));
            case "price_desc" -> listingService.search(filter, since, PageRequest.of(safePage, safeSize, Sort.by(Sort.Order.desc("price").nullsLast())));
            default -> listingService.searchRecent(filter, since, PageRequest.of(safePage, safeSize));
        };
    }

    @GetMapping("/batch")
    public java.util.List<ListingSummary> batch(@RequestParam java.util.List<Long> ids) {
        return listingService.byIds(ids);
    }

    @GetMapping("/{id:\\d+}/similaires")
    public java.util.List<ListingSummary> similar(@PathVariable Long id, @RequestParam(defaultValue = "8") int size) {
        return similarListings.of(id, size);
    }

    @GetMapping("/{id:\\d+}")
    public ListingDetail get(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return user == null ? listingService.get(id) : listingService.get(id, user.id(), user.role());
    }

    @GetMapping("/mine")
    public PageResponse<ListingSummary> mine(@AuthenticationPrincipal AuthenticatedUser user,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return listingService.mine(user.id(), PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50)));
    }

    @PostMapping("/{id:\\d+}/contact")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void contact(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                        @RequestParam(required = false) String channel, @RequestParam(required = false) String src,
                        @org.springframework.web.bind.annotation.RequestHeader(value = "X-Ferraille-Staff", required = false) String staff) {
        if ("1".equals(staff) || (user != null && ("ADMIN".equals(user.role()) || listingService.isSeller(id, user.id())))) {
            return;
        }
        listingService.recordContact(id);
        messageService.recordEvent(id, channel, src);
    }

    public record BulkRequest(@jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max = 10)
                              java.util.List<@Valid ListingRequest> listings) {
    }

    public record SoldRequest(Boolean viaFerraille) {
    }

    @PostMapping("/{id:\\d+}/sold")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sold(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id, @RequestBody SoldRequest request) {
        listingService.markSold(user.id(), id, request.viaFerraille());
    }

    @PostMapping("/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    public java.util.List<ListingDetail> bulk(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody BulkRequest request) {
        return listingService.createBulk(user.id(), request.listings());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ListingDetail create(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody ListingRequest request) {
        return listingService.create(user.id(), request);
    }

    @PutMapping("/{id:\\d+}")
    public ListingDetail update(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                                @Valid @RequestBody ListingRequest request) {
        return listingService.update(user.id(), id, request);
    }

    public record PhotosRequest(@jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max = 8)
                                java.util.List<@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 400) String> photos) {
    }

    @PutMapping("/{id:\\d+}/photos")
    public ListingDetail updatePhotos(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                                      @Valid @RequestBody PhotosRequest request) {
        return listingService.updatePhotos(user.id(), "ADMIN".equals(user.role()), id, request.photos());
    }

    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        listingService.archive(user.id(), id);
    }
}
