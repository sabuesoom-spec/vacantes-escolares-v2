package pe.edu.vacantes.service;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import pe.edu.vacantes.model.AuditEvent;
import pe.edu.vacantes.repository.AuditEventRepository;

@Service
public class AuditService {
    private static final Logger LOG = LoggerFactory.getLogger(AuditService.class);
    private static final Set<String> LEVELS = Set.of("INFO", "WARN", "ERROR");
    /** Routine session/navigation actions stay in file logs rather than bloating audit_events. */
    private static final Set<String> ROUTINE_DB_SKIP_ACTIONS = Set.of("LOGOUT");

    private final AuditEventRepository events;
    private final TransactionTemplate separateTransaction;

    public AuditService(AuditEventRepository events, PlatformTransactionManager transactions) {
        this.events = events;
        separateTransaction = new TransactionTemplate(transactions);
        separateTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Writes technical/diagnostic entries only to application logs (file/console). */
    public void recordTechnical(String level, String action, String target, String detail) {
        String selected = level == null ? "INFO" : level.toUpperCase(Locale.ROOT);
        String msg = "LOG_TECNICO accion={} referencia={} nivel={} detalle={}";
        Object[] args = {safe(action, 50), safe(target, 100), selected, safe(detail, 250)};
        switch (selected) {
            case "WARN" -> LOG.warn(msg, args);
            case "ERROR" -> LOG.error(msg, args);
            default -> LOG.info(msg, args);
        }
    }

    /** Report success only after the business transaction actually commits. */
    public void recordAfterCommit(String actor, String action, String target, String detail) {
        if (action != null && ROUTINE_DB_SKIP_ACTIONS.contains(action.toUpperCase(Locale.ROOT))) {
            recordTechnical("INFO", action, target, detail);
            return;
        }
        String origin = requestIp();
        Runnable save = () -> {
            try {
                separateTransaction.executeWithoutResult(transaction ->
                        record(actor, action, target, detail, "INFO", origin));
            } catch (RuntimeException failure) {
                LOG.error("No se pudo guardar el resultado de auditoría accion={}. Tipo={}",
                        safe(action, 50), failure.getClass().getSimpleName());
            }
        };
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { save.run(); }
            });
        } else {
            save.run();
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String actor, String action, String target, String detail) {
        record(actor, action, target, detail, "INFO", requestIp());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String actor, String action, String target, String detail,
                       String level, String originIp) {
        String selected = level == null ? "INFO" : level.toUpperCase(Locale.ROOT);
        String normalizedLevel = LEVELS.contains(selected) ? selected : "INFO";
        String normalizedAction = safe(action == null ? "EVENTO" : action, 50);

        if ("INFO".equals(normalizedLevel) && ROUTINE_DB_SKIP_ACTIONS.contains(normalizedAction.toUpperCase(Locale.ROOT))) {
            recordTechnical(normalizedLevel, normalizedAction, target, detail);
            return;
        }

        AuditEvent event = new AuditEvent();
        event.setActor(safe(actor == null ? "anonimo" : actor, 190));
        event.setAction(normalizedAction);
        event.setTarget(safe(target, 100));
        event.setDetail(safe(detail, 250));
        event.setLevel(normalizedLevel);
        event.setOriginIp(originIp != null && originIp.matches("[0-9a-fA-F:.%]{1,64}")
                ? originIp : "no_disponible");
        event.setCreatedAt(Instant.now());
        events.saveAndFlush(event);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { writeLog(event); }
            });
        } else {
            writeLog(event);
        }
    }

    private void writeLog(AuditEvent event) {
        String message = "AUDITORIA actor={} accion={} referencia={} nivel={} origen={} detalle={}";
        Object[] values = {event.getActor(), event.getAction(), event.getTarget(),
                event.getLevel(), event.getOriginIp(), event.getDetail()};
        switch (event.getLevel()) {
            case "WARN" -> LOG.warn(message, values);
            case "ERROR" -> LOG.error(message, values);
            default -> LOG.info(message, values);
        }
    }

    private String requestIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest().getRemoteAddr();
        }
        return null;
    }

    private String redact(String value) {
        if (value == null) return null;
        return value.replaceAll("(?i)(password|contraseña|secret(?:_key)?|token|authorization)(\\s*[:=]\\s*)(\"[^\"]*\"|'[^']*'|\\S+)", "$1$2[omitido]")
                .replaceAll("(?<![\\w-])[0-9]{8}(?![\\w-])", "[documento omitido]");
    }

    private String safe(String value, int maximum) {
        if (value == null) return null;
        String safe = redact(value).replaceAll("\\p{Cntrl}", " ").trim();
        return safe.length() <= maximum ? safe : safe.substring(0, maximum);
    }
}