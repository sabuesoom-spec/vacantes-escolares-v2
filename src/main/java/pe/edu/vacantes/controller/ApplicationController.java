package pe.edu.vacantes.controller;

import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Principal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.edu.vacantes.dto.ApplicationForm;
import pe.edu.vacantes.exception.BusinessException;
import pe.edu.vacantes.exception.InvalidApplicationStateException;
import pe.edu.vacantes.model.AcademicOffer;
import pe.edu.vacantes.model.ApplicationDocument;
import pe.edu.vacantes.model.ApplicationStatus;
import pe.edu.vacantes.model.EducationModality;
import pe.edu.vacantes.model.SchoolApplication;
import pe.edu.vacantes.repository.AcademicOfferRepository;
import pe.edu.vacantes.repository.ApplicationDocumentRepository;
import pe.edu.vacantes.service.ApplicationService;

@Controller
@RequestMapping("/solicitudes")
public class ApplicationController {

    private static final ZoneId LIMA_ZONE = ZoneId.of("America/Lima");

    private final ApplicationService service;
    private final AcademicOfferRepository offers;
    private final ApplicationDocumentRepository documents;
    private final Path uploadRoot;

    public ApplicationController(ApplicationService service,
                                 AcademicOfferRepository offers,
                                 ApplicationDocumentRepository documents,
                                 @Value("${app.uploads.dir:uploads/documents}") String uploadDir) {
        this.service = service;
        this.offers = offers;
        this.documents = documents;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @GetMapping
    public String list(Principal principal, Model model) {
        List<SchoolApplication> applications = service.listForGuardian(principal.getName());
        model.addAttribute("applications", applications);
        model.addAttribute("total", applications.size());
        model.addAttribute("pending", applications.stream().filter(SchoolApplication::isWithdrawable).count());
        model.addAttribute("approved", applications.stream()
                .filter(application -> application.getStatus() == ApplicationStatus.APROBADA).count());
        model.addAttribute("pageTitle", "Mis solicitudes");
        return "guardian/list";
    }

    @GetMapping("/nueva")
    public String newApplication(Model model) {
        model.addAttribute("applicationForm", new ApplicationForm());
        return form(model, false, null);
    }

    @PostMapping("/nueva")
    public String create(@Valid @ModelAttribute("applicationForm") ApplicationForm applicationForm,
                         BindingResult errors, Principal principal, Model model,
                         RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return form(model, false, null);
        }
        try {
            SchoolApplication application = service.create(applicationForm, principal.getName());
            flash.addFlashAttribute("success",
                    "Tu solicitud fue enviada. Puedes consultar su estado desde esta página.");
            return "redirect:/solicitudes/" + application.getId();
        } catch (BusinessException exception) {
            throw exception;
        } catch (IllegalArgumentException exception) {
            errors.reject("application.invalid", exception.getMessage());
            return form(model, false, null);
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable String id, Principal principal, Model model) {
        SchoolApplication application = service.getForGuardian(id, principal.getName());
        model.addAttribute("schoolApplication", application);
        model.addAttribute("history", service.history(id));
        model.addAttribute("documents", documents.findByApplicationIdOrderByUploadedAtAsc(id));
        model.addAttribute("staffView", false);
        model.addAttribute("pageTitle", application.getReference());
        return "application/detail";
    }

    @PostMapping("/{id}/documentos")
    public String uploadDocument(@PathVariable String id,
                                 @RequestParam("docType") String docType,
                                 @RequestParam("file") MultipartFile file,
                                 Principal principal,
                                 RedirectAttributes flash) throws IOException {
        SchoolApplication application = service.getForGuardian(id, principal.getName());
        if (file == null || file.isEmpty()) {
            flash.addFlashAttribute("error", "Selecciona un archivo antes de adjuntar.");
            return "redirect:/solicitudes/" + id;
        }
        if (file.getSize() > 5L * 1024 * 1024) {
            flash.addFlashAttribute("error", "El archivo no puede superar los 5 MB.");
            return "redirect:/solicitudes/" + id;
        }
        String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
        if (!List.of("application/pdf", "image/jpeg", "image/png").contains(contentType)) {
            flash.addFlashAttribute("error", "Solo se permiten archivos PDF, JPG o PNG.");
            return "redirect:/solicitudes/" + id;
        }

        String originalName = file.getOriginalFilename() != null && !file.getOriginalFilename().isBlank()
                ? Path.of(file.getOriginalFilename()).getFileName().toString()
                : "adjunto";
        String storedName = UUID.randomUUID() + "_" + originalName;
        Path targetDir = uploadRoot.resolve(application.getId()).normalize();
        Files.createDirectories(targetDir);
        Path targetFile = targetDir.resolve(storedName).normalize();
        if (!targetFile.startsWith(targetDir)) {
            throw new IllegalArgumentException("Ruta de archivo no válida.");
        }
        Files.write(targetFile, file.getBytes());

        ApplicationDocument doc = new ApplicationDocument();
        doc.setApplication(application);
        doc.setDocType(docType != null && !docType.isBlank() ? docType.trim() : "DOCUMENTO_ADICIONAL");
        doc.setOriginalFilename(originalName);
        doc.setStoredFilename(storedName);
        doc.setContentType(contentType);
        doc.setFileSize(file.getSize());
        documents.save(doc);

        flash.addFlashAttribute("success", "Documento adjuntado correctamente.");
        return "redirect:/solicitudes/" + id;
    }

    @GetMapping("/{id}/documentos/{docId}")
    public ResponseEntity<Resource> downloadDocument(@PathVariable String id,
                                                     @PathVariable Long docId,
                                                     Principal principal) throws IOException {
        service.getForGuardian(id, principal.getName());
        ApplicationDocument doc = documents.findByIdAndApplicationId(docId, id)
                .orElseThrow(() -> new IllegalArgumentException("Documento no encontrado."));
        Path filePath = uploadRoot.resolve(id).resolve(doc.getStoredFilename()).normalize();
        if (!filePath.startsWith(uploadRoot.resolve(id).normalize()) || !Files.exists(filePath)) {
            throw new IllegalArgumentException("El archivo adjunto no está disponible en el servidor.");
        }
        byte[] bytes = Files.readAllBytes(filePath);
        ByteArrayResource resource = new ByteArrayResource(bytes);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(doc.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + doc.getOriginalFilename().replace("\"", "") + "\"")
                .contentLength(bytes.length)
                .body(resource);
    }

    @GetMapping("/{id}/editar")
    public String edit(@PathVariable String id, Principal principal, Model model) {
        SchoolApplication application = service.getForGuardian(id, principal.getName());
        if (!application.isEditable()) {
            throw new InvalidApplicationStateException(InvalidApplicationStateException.Reason.NOT_EDITABLE);
        }
        ApplicationForm applicationForm = new ApplicationForm();
        applicationForm.setModality(application.getOffer().getModality());
        applicationForm.setOfferId(application.getOffer().getId());
        applicationForm.setStudentFirstNames(application.getStudentFirstNames());
        applicationForm.setStudentLastNames(application.getStudentLastNames());
        applicationForm.setStudentDocument(application.getStudentDocument());
        applicationForm.setBirthDate(application.getBirthDate());
        applicationForm.setAddress(application.getAddress());
        applicationForm.setGuardianMessage(application.getGuardianMessage());
        applicationForm.setVersion(application.getVersion());
        model.addAttribute("applicationForm", applicationForm);
        return form(model, true, id);
    }

    @PostMapping("/{id}/editar")
    public String update(@PathVariable String id,
                         @Valid @ModelAttribute("applicationForm") ApplicationForm applicationForm,
                         BindingResult errors, Principal principal, Model model,
                         RedirectAttributes flash) {
        service.getForGuardian(id, principal.getName());
        if (errors.hasErrors()) {
            return form(model, true, id);
        }
        try {
            service.update(id, applicationForm, principal.getName());
            flash.addFlashAttribute("success", "Los cambios fueron enviados a admisiones.");
            return "redirect:/solicitudes/" + id;
        } catch (BusinessException exception) {
            throw exception;
        } catch (IllegalArgumentException exception) {
            errors.reject("application.invalid", exception.getMessage());
            return form(model, true, id);
        }
    }

    @PostMapping("/{id}/retirar")
    public String withdraw(@PathVariable String id, @RequestParam Long version,
                           Principal principal, RedirectAttributes flash) {
        service.withdraw(id, version, principal.getName());
        flash.addFlashAttribute("success", "La solicitud fue retirada.");
        return "redirect:/solicitudes/" + id;
    }

    private String form(Model model, boolean editing, String id) {
        LocalDate today = LocalDate.now(LIMA_ZONE);
        List<AcademicOffer> openOffers = offers.findByActiveTrueOrderByIdAsc().stream()
                .filter(offer -> offer.isOpenOn(today))
                .toList();
        int schoolYear = openOffers.isEmpty() ? 2027 : openOffers.get(0).getSchoolYear();
        String campusName = openOffers.isEmpty() ? "Sede de referencia" : openOffers.get(0).getCampus();

        model.addAttribute("modalities", EducationModality.values());
        model.addAttribute("offers", openOffers);
        model.addAttribute("schoolYear", schoolYear);
        model.addAttribute("campusName", campusName);
        model.addAttribute("editing", editing);
        model.addAttribute("applicationId", id);
        model.addAttribute("pageTitle", editing ? "Actualizar solicitud" : "Nueva solicitud");
        model.addAttribute("formAction", editing
                ? "/solicitudes/" + id + "/editar" : "/solicitudes/nueva");
        return "guardian/form";
    }
}