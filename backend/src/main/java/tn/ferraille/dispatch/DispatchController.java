package tn.ferraille.dispatch;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.dispatch.DispatchService.AdminDispatch;
import tn.ferraille.dispatch.DispatchService.AnswerRequest;
import tn.ferraille.dispatch.DispatchService.DispatchView;
import tn.ferraille.dispatch.DispatchService.Offer;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DispatchController {

    private final DispatchService service;

    @GetMapping("/admin/dispatch/tracking")
    public List<DispatchService.TrackedRequest> tracking() {
        return service.tracking();
    }

    @GetMapping("/r/{token}")
    public DispatchView view(@PathVariable String token) {
        return service.view(token);
    }

    @PostMapping("/r/{token}")
    public DispatchView answer(@PathVariable String token, @Valid @RequestBody AnswerRequest body) {
        return service.answer(token, body);
    }

    @GetMapping("/requests/{id:\\d+}/offers")
    public List<Offer> offers(@PathVariable Long id) {
        return service.offers(id);
    }

    @GetMapping("/requests/offer-counts")
    public Map<Long, Integer> offerCounts(@RequestParam String ids) {
        List<Long> list = Arrays.stream(ids.split(",")).map(String::trim).filter(s -> s.matches("\\d{1,12}"))
                .limit(100).map(Long::valueOf).toList();
        return service.offerCounts(list);
    }

    @GetMapping("/admin/dispatch")
    public AdminDispatch admin() {
        return service.admin();
    }

    @GetMapping("/admin/dispatch/invites")
    public List<DispatchService.Invite> invites() {
        return service.invites();
    }

    @PostMapping("/admin/dispatch/invites/{sellerId:\\d+}/sent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void invited(@PathVariable Long sellerId) {
        service.markInvited(sellerId);
    }

    @PostMapping("/admin/dispatch/{id:\\d+}/sent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sent(@PathVariable Long id) {
        service.markSent(id);
    }

    @DeleteMapping("/admin/dispatch/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void skip(@PathVariable Long id) {
        service.skip(id);
    }

    @PostMapping("/admin/dispatch/refresh")
    public Map<String, Integer> refresh() {
        return Map.of("created", service.redispatchOpen());
    }
}
