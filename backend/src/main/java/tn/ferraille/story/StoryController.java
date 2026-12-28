package tn.ferraille.story;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tn.ferraille.security.AuthenticatedUser;
import tn.ferraille.story.StoryRules.SellerStories;
import tn.ferraille.story.StoryService.MyStory;

import java.io.IOException;
import java.util.List;

/**
 * Stories des vendeurs.
 */
@RestController
@RequiredArgsConstructor
public class StoryController {

    private final StoryService service;

    /**
     * Stories visibles en haut de l'accueil.
     *
     * @return un groupe par vendeur
     */
    @GetMapping("/api/stories")
    public List<SellerStories> active() {
        return service.active();
    }

    /**
     * Stories visibles d'un vendeur, pour sa vitrine.
     *
     * @param sellerId vendeur
     * @return ses stories
     */
    @GetMapping("/api/sellers/{sellerId}/stories")
    public List<SellerStories> ofSeller(@PathVariable long sellerId) {
        return service.ofSeller(sellerId);
    }

    /**
     * Stories du vendeur connecté.
     *
     * @param user vendeur connecté
     * @return ses stories des dernières 24 heures
     */
    @GetMapping("/api/stories/mine")
    public List<MyStory> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.mine(user);
    }

    /**
     * Publie une story.
     *
     * @param user      vendeur connecté
     * @param file      photo ou vidéo
     * @param caption   légende facultative
     * @param listingId annonce liée facultative
     * @return la story créée
     * @throws IOException si l'écriture échoue
     */
    @PostMapping("/api/stories")
    @ResponseStatus(HttpStatus.CREATED)
    public MyStory create(@AuthenticationPrincipal AuthenticatedUser user, @RequestParam("file") MultipartFile file,
                          @RequestParam(value = "caption", required = false) String caption,
                          @RequestParam(value = "listingId", required = false) Long listingId) throws IOException {
        return service.create(user, file, caption, listingId);
    }

    /**
     * Retire une story.
     *
     * @param user utilisateur connecté, vendeur de la story ou administrateur
     * @param id   story à retirer
     */
    @DeleteMapping("/api/stories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable long id) {
        service.remove(user, id);
    }

    /**
     * Compte une vue.
     *
     * @param id story vue
     */
    @PostMapping("/api/stories/{id}/vue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void view(@PathVariable long id) {
        service.view(id);
    }

    /**
     * Signale une story.
     *
     * @param id story signalée
     */
    @PostMapping("/api/stories/{id}/signaler")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void report(@PathVariable long id) {
        service.report(id);
    }
}
