package com.barangayconnect.service;

import com.barangayconnect.dao.AttachmentDAO;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Attachment;
import com.barangayconnect.model.PendingFile;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;

/**
 * Uploaded files: validation, storage and access control.
 *
 * <p><b>Validation:</b> only JPG, PNG, GIF, PDF, DOC and DOCX files, at most 5 MB each and
 * 3 per record. The first bytes of the file must match its extension, so a renamed program
 * file is refused.</p>
 *
 * <p><b>Access:</b> the Admin may open every file. A resident may open a file only if the
 * module that owns it says so (each service registers a rule, for example "the complaint
 * belongs to this resident" or "the announcement is published").</p>
 */
public class AttachmentService {

    public static final String COMPLAINT = "COMPLAINT";
    public static final String REQUEST = "REQUEST";
    public static final String EMERGENCY = "EMERGENCY";
    public static final String LOST_FOUND = "LOST_FOUND";
    public static final String ANNOUNCEMENT = "ANNOUNCEMENT";
    public static final String EVENT = "EVENT";
    public static final String PROFILE = "PROFILE";

    public static final int MAX_BYTES = 5 * 1024 * 1024;
    public static final int MAX_FILES = 3;

    private static final Map<String, String> TYPES = Map.of(
            "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png", "gif", "image/gif",
            "pdf", "application/pdf", "doc", "application/msword",
            "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    /** Text for file choosers and messages. */
    public static final String ALLOWED_TEXT = "JPG, PNG, GIF, PDF, DOC or DOCX, up to 5 MB each";
    public static final String IMAGES_TEXT = "JPG, PNG or GIF, up to 5 MB";

    private final AttachmentDAO attachmentDAO;
    private final Map<String, BiPredicate<User, Integer>> residentAccessRules = new ConcurrentHashMap<>();

    public AttachmentService(AttachmentDAO attachmentDAO) {
        this.attachmentDAO = attachmentDAO;
    }

    /** Called by each module service: may this resident open files of this record? */
    public void registerResidentAccess(String module, BiPredicate<User, Integer> rule) {
        residentAccessRules.put(module, rule);
    }

    /**
     * Reads a file chosen in the UI, refusing oversized or unsupported files before
     * the whole file is read into memory.
     */
    public PendingFile readFile(Path path, boolean imagesOnly) {
        try {
            if (Files.size(path) > MAX_BYTES) {
                throw new ValidationException(path.getFileName() + " is larger than 5 MB.");
            }
            PendingFile file = new PendingFile(path.getFileName().toString(), Files.readAllBytes(path));
            validate(List.of(file), imagesOnly);
            return file;
        } catch (IOException e) {
            throw new ValidationException("The file could not be read: " + e.getMessage());
        }
    }

    /** Checks number, size, type and content of the files. */
    public void validate(List<PendingFile> files, boolean imagesOnly) {
        if (files == null) {
            return;
        }
        if (files.size() > MAX_FILES) {
            throw new ValidationException("You can attach at most " + MAX_FILES + " files.");
        }
        for (PendingFile file : files) {
            String type = contentType(file.fileName());
            if (type == null || (imagesOnly && !type.startsWith("image/"))) {
                throw new ValidationException(file.fileName() + " is not an allowed file. Use "
                        + (imagesOnly ? IMAGES_TEXT : ALLOWED_TEXT) + ".");
            }
            if (file.size() == 0) {
                throw new ValidationException(file.fileName() + " is empty.");
            }
            if (file.size() > MAX_BYTES) {
                throw new ValidationException(file.fileName() + " is larger than 5 MB.");
            }
            if (!contentMatches(type, file.data())) {
                throw new ValidationException(file.fileName() + " does not look like a real "
                        + extension(file.fileName()).toUpperCase(Locale.ROOT) + " file.");
            }
        }
    }

    /** Saves files for a record inside the caller's transaction. */
    void saveAll(Connection conn, String module, int recordId, List<PendingFile> files, User actor)
            throws SQLException {
        if (files == null) {
            return;
        }
        for (PendingFile file : files) {
            attachmentDAO.insert(conn, module, recordId, cleanName(file.fileName()), contentType(file.fileName()),
                    file.data(), actor == null ? null : actor.getId());
        }
    }

    /** Saves one file (used for profile pictures) and returns its id. */
    int save(Connection conn, String module, Integer recordId, PendingFile file, User actor) throws SQLException {
        return attachmentDAO.insert(conn, module, recordId, cleanName(file.fileName()),
                contentType(file.fileName()), file.data(), actor.getId());
    }

    /** Files of a record, if the user may see that record. */
    public List<Attachment> listFor(User actor, String module, int recordId) {
        requireAccess(actor, module, recordId);
        return attachmentDAO.findFor(module, recordId);
    }

    /** Loads the bytes of a file, if the user may see the record it belongs to. */
    public byte[] open(User actor, int attachmentId) {
        Attachment meta = attachmentDAO.findById(attachmentId)
                .orElseThrow(() -> new ValidationException("The file no longer exists."));
        requireAccess(actor, meta.module(), meta.recordId());
        return attachmentDAO.loadData(attachmentId);
    }

    public Attachment getInfo(User actor, int attachmentId) {
        Attachment meta = attachmentDAO.findById(attachmentId)
                .orElseThrow(() -> new ValidationException("The file no longer exists."));
        requireAccess(actor, meta.module(), meta.recordId());
        return meta;
    }

    private void requireAccess(User actor, String module, Integer recordId) {
        AccessGuard.requireLoggedIn(actor);
        if (actor.isAdmin()) {
            return;
        }
        BiPredicate<User, Integer> rule = residentAccessRules.get(module);
        if (rule == null || recordId == null || !rule.test(actor, recordId)) {
            throw new AuthorizationException("You can only open files of your own records.");
        }
    }

    public static String contentType(String fileName) {
        return TYPES.get(extension(fileName));
    }

    private static String extension(String fileName) {
        int dot = fileName == null ? -1 : fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String cleanName(String fileName) {
        String name = Path.of(fileName).getFileName().toString().replaceAll("[\\\\/:*?\"<>|]", "_");
        return name.length() <= 200 ? name : name.substring(name.length() - 200);
    }

    /** Compares the first bytes of the file with the signature of its type. */
    private static boolean contentMatches(String type, byte[] d) {
        if (d.length < 4) {
            return false;
        }
        return switch (type) {
            case "image/jpeg" -> (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF;
            case "image/png" -> (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G';
            case "image/gif" -> d[0] == 'G' && d[1] == 'I' && d[2] == 'F' && d[3] == '8';
            case "application/pdf" -> d[0] == '%' && d[1] == 'P' && d[2] == 'D' && d[3] == 'F';
            case "application/msword" -> (d[0] & 0xFF) == 0xD0 && (d[1] & 0xFF) == 0xCF
                    && (d[2] & 0xFF) == 0x11 && (d[3] & 0xFF) == 0xE0;
            default -> d[0] == 'P' && d[1] == 'K' && d[2] == 3 && d[3] == 4; // DOCX is a ZIP file
        };
    }
}
