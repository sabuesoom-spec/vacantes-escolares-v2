package pe.edu.vacantes.controller;

import java.security.Principal;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.edu.vacantes.model.AcademicOffer;
import pe.edu.vacantes.model.AuditEvent;
import pe.edu.vacantes.model.Role;
import pe.edu.vacantes.model.UserAccount;
import pe.edu.vacantes.repository.AcademicOfferRepository;
import pe.edu.vacantes.repository.AuditEventRepository;
import pe.edu.vacantes.repository.UserAccountRepository;
import pe.edu.vacantes.service.AuditService;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserAccountRepository users;
    private final AuditEventRepository audits;
    private final AcademicOfferRepository offers;
    private final AuditService audit;

    public AdminController(UserAccountRepository users,
                           AuditEventRepository audits,
                           AcademicOfferRepository offers,
                           AuditService audit) {
        this.users = users;
        this.audits = audits;
        this.offers = offers;
        this.audit = audit;
    }

    @GetMapping("/usuarios")
    public String users(Principal principal, Model model) {
        requireAdmin(principal);
        model.addAttribute("users", users.findAll(Sort.by(Sort.Direction.DESC, "createdAt")));
        model.addAttribute("pageTitle", "Usuarios");
        return "admin/users";
    }

    @PostMapping("/usuarios/{id}/estado")
    @Transactional
    public String toggle(@PathVariable Long id, @RequestParam boolean enabled,
                         Principal principal, RedirectAttributes flash) {
        UserAccount actor = requireAdmin(principal);
        UserAccount target = users.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la cuenta."));
        if (target.getId().equals(actor.getId()) || target.getRole() != Role.APODERADO) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Desde esta pantalla solo puedes cambiar el estado de cuentas de apoderados.");
        }
        target.setEnabled(enabled);
        users.saveAndFlush(target);
        audit.recordAfterCommit(actor.getEmail(), enabled ? "CUENTA_ACTIVADA" : "CUENTA_DESACTIVADA",
                target.getId().toString(), "Se actualizó el estado de una cuenta de apoderado.");
        flash.addFlashAttribute("success", enabled ? "La cuenta fue activada." : "La cuenta fue desactivada.");
        return "redirect:/admin/usuarios";
    }

    @GetMapping("/vacantes")
    public String offers(Principal principal, Model model) {
        requireAdmin(principal);
        model.addAttribute("offers", offers.findAllByOrderByIdAsc());
        model.addAttribute("pageTitle", "Gestión de vacantes");
        return "admin/offers";
    }

    @PostMapping("/vacantes/{id}/cupo")
    @Transactional
    public String updateCapacity(@PathVariable Long id,
                                 @RequestParam int capacity,
                                 Principal principal,
                                 RedirectAttributes flash) {
        UserAccount actor = requireAdmin(principal);
        if (capacity < 0 || capacity > 500) {
            flash.addFlashAttribute("error", "El cupo debe estar entre 0 y 500 vacantes.");
            return "redirect:/admin/vacantes";
        }
        AcademicOffer offer = offers.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la oferta académica."));
        int previousCapacity = offer.getCapacity();
        offer.setCapacity(capacity);
        offers.saveAndFlush(offer);
        audit.recordAfterCommit(actor.getEmail(), "OFERTA_CUPO_ACTUALIZADO", offer.getId().toString(),
                offer.getModality().name() + " - " + offer.getGrade().getLabel()
                        + ": cupo " + previousCapacity + " → " + capacity);
        flash.addFlashAttribute("success", "Se actualizó el cupo de " + offer.getGrade().getLabel() + ".");
        return "redirect:/admin/vacantes";
    }

    @PostMapping("/vacantes/{id}/estado")
    @Transactional
    public String toggleOffer(@PathVariable Long id,
                              @RequestParam boolean active,
                              Principal principal,
                              RedirectAttributes flash) {
        UserAccount actor = requireAdmin(principal);
        AcademicOffer offer = offers.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la oferta académica."));
        offer.setActive(active);
        offers.saveAndFlush(offer);
        audit.recordAfterCommit(actor.getEmail(), active ? "OFERTA_HABILITADA" : "OFERTA_DESHABILITADA",
                offer.getId().toString(),
                offer.getModality().name() + " - " + offer.getGrade().getLabel()
                        + ": " + (active ? "habilitada" : "deshabilitada"));
        flash.addFlashAttribute("success", active ? "Oferta habilitada." : "Oferta deshabilitada.");
        return "redirect:/admin/vacantes";
    }

    @GetMapping("/auditoria")
    public String audit(@RequestParam(required = false, defaultValue = "") String level,
                        @RequestParam(required = false, defaultValue = "") String action,
                        Principal principal, Model model) {
        requireAdmin(principal);
        String lvl = level == null ? "" : level.trim().toUpperCase();
        String act = action == null ? "" : action.trim().toUpperCase();

        List<AuditEvent> filtered = audits.findTop150ByOrderByCreatedAtDesc().stream()
                .filter(ev -> lvl.isEmpty() || lvl.equalsIgnoreCase(ev.getLevel()))
                .filter(ev -> act.isEmpty() || (ev.getAction() != null && ev.getAction().toUpperCase().contains(act)))
                .toList();

        model.addAttribute("events", filtered);
        model.addAttribute("levelFilter", lvl);
        model.addAttribute("actionFilter", act);
        model.addAttribute("pageTitle", "Registro de actividad");
        return "admin/audit";
    }

    private UserAccount requireAdmin(Principal principal) {
        UserAccount actor = users.findByEmailIgnoreCase(principal.getName()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes acceso a esta sección."));
        if (!actor.isEnabled() || actor.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes acceso a esta sección.");
        }
        return actor;
    }
}