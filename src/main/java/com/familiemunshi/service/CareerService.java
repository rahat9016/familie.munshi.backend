package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.service.FileStorageService;
import com.familiemunshi.common.service.StorageCleanup;
import com.familiemunshi.common.utils.Util;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Job openings and the applications sent for them. */
@Service
@RequiredArgsConstructor
public class CareerService {

    public record Career(UUID id, String title, String image, String salaryRange, String description, int vacancy,
                         String location, String experience, LocalDate deadline, boolean status,
                         long applicants, Instant createdAt, Instant updatedAt) {
    }

    public record Applicant(UUID id, UUID careerId, String jobTitle, String name, String email, String phone,
                            String coverLetter, String resumeName, Instant createdAt) {
    }

    /** Values for create (all required) or update (null = keep). */
    public record CareerInput(String title, String image, String salaryRange, String description, Integer vacancy,
                              String location, String experience, LocalDate deadline, Boolean status) {
    }

    public record ApplicationInput(String name, String email, String phone, String coverLetter) {
    }

    public record Resume(String filename, InputStream content) {
    }

    private static final Set<String> RESUME_EXTENSIONS = Set.of("pdf", "doc", "docx");
    private static final long RESUME_MAX_BYTES = 5L * 1024 * 1024;

    private final NamedParameterJdbcTemplate jdbc;
    private final CmsImageService images;
    private final FileStorageService storage;
    private final StorageCleanup cleanup;

    private RowMapper<Career> careerRow() {
        return (rs, i) -> new Career(
            rs.getObject("id", UUID.class), rs.getString("title"), images.url(rs.getString("image_key")),
            rs.getString("salary_range"), rs.getString("description"), rs.getInt("vacancy"),
            rs.getString("location"), rs.getString("experience"), rs.getObject("deadline", LocalDate.class),
            rs.getBoolean("is_active"), rs.getLong("applicants"),
            rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant());
    }

    private static final RowMapper<Applicant> APPLICANT_ROW = (rs, i) -> new Applicant(
            rs.getObject("id", UUID.class), rs.getObject("career_id", UUID.class), rs.getString("job_title"),
            rs.getString("name"), rs.getString("email"), rs.getString("phone"), rs.getString("cover_letter"),
            rs.getString("resume_name"), rs.getTimestamp("created_at").toInstant());

    private static final String CAREER_SELECT = """
            SELECT c.*, (SELECT count(*) FROM career_applicants a WHERE a.career_id = c.id) AS applicants
            FROM careers c""";

    // ── admin ───────────────────────────────────────────────────────────

    /** status: "active" | "inactive" | null (all). */
    @Transactional(readOnly = true)
    public Page<Career> page(int page, int size, String search, String status) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        String where = careerWhere(search, status, p);
        long total = count("SELECT count(*) FROM careers c" + where, p);
        p.addValue("limit", size).addValue("offset", (long) (page - 1) * size);
        List<Career> rows = jdbc.query(CAREER_SELECT + where + " ORDER BY c.created_at DESC, c.id LIMIT :limit OFFSET :offset",
                p, careerRow());
        return new PageImpl<>(rows, PageRequest.of(page - 1, size), total);
    }

    @Transactional(readOnly = true)
    public Career get(UUID id) {
        return jdbc.query(CAREER_SELECT + " WHERE c.id = :id", new MapSqlParameterSource("id", id), careerRow())
                .stream().findFirst().orElseThrow(() -> new ResourceNotFoundException("careerNotFound", id));
    }

    @Transactional
    public Career create(CareerInput in) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO careers (id, title, image_key, salary_range, description, vacancy, location, experience, deadline, is_active)
                VALUES (:id, :title, :image, :salary, :description, :vacancy, :location, :experience, :deadline, :active)
                """, new MapSqlParameterSource()
                .addValue("id", id).addValue("title", in.title().trim())
                .addValue("image", blankToNull(images.toKey(in.image())))
                .addValue("salary", trim(in.salaryRange())).addValue("description", Util.sanitizeHtml(trim(in.description())))
                .addValue("vacancy", in.vacancy()).addValue("location", trim(in.location()))
                .addValue("experience", trim(in.experience())).addValue("deadline", in.deadline())
                .addValue("active", Boolean.TRUE.equals(in.status())));
        return get(id);
    }

    @Transactional
    public Career update(UUID id, CareerInput in) {
        String oldImage = jdbc.query("SELECT image_key FROM careers WHERE id = :id", new MapSqlParameterSource("id", id),
                        (rs, i) -> rs.getString(1)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("careerNotFound", id));
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        StringBuilder set = new StringBuilder("updated_at = now()");
        if (in.title() != null) set(set, p, "title", in.title().trim());
        if (in.salaryRange() != null) set(set, p, "salary_range", in.salaryRange().trim());
        if (in.description() != null) set(set, p, "description", Util.sanitizeHtml(in.description().trim()));
        if (in.vacancy() != null) set(set, p, "vacancy", in.vacancy());
        if (in.location() != null) set(set, p, "location", in.location().trim());
        if (in.experience() != null) set(set, p, "experience", in.experience().trim());
        if (in.deadline() != null) set(set, p, "deadline", in.deadline());
        if (in.status() != null) set(set, p, "is_active", in.status());
        String newImage = images.toKey(in.image());
        if (newImage != null) set(set, p, "image_key", blankToNull(newImage));
        jdbc.update("UPDATE careers SET " + set + " WHERE id = :id", p);
        if (newImage != null) images.releaseIfUnused(oldImage, newImage);
        return get(id);
    }

    @Transactional
    public void delete(UUID id) {
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        String image = jdbc.query("SELECT image_key FROM careers WHERE id = :id", p, (rs, i) -> rs.getString(1))
                .stream().findFirst().orElseThrow(() -> new ResourceNotFoundException("careerNotFound", id));
        List<String> resumes = jdbc.queryForList("SELECT resume_key FROM career_applicants WHERE career_id = :id", p, String.class);
        jdbc.update("DELETE FROM careers WHERE id = :id", p);
        images.releaseIfUnused(image, null);
        cleanup.deleteAfterCommit(resumes);
    }

    @Transactional(readOnly = true)
    public Page<Applicant> applicants(int page, int size, String search, UUID careerId) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (careerId != null) {
            where.append(" AND a.career_id = :career");
            p.addValue("career", careerId);
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (a.name ILIKE :q ESCAPE '!' OR a.email ILIKE :q ESCAPE '!' OR a.phone ILIKE :q ESCAPE '!' OR c.title ILIKE :q ESCAPE '!')");
            p.addValue("q", Util.toSearchPattern(search.trim()));
        }
        String from = " FROM career_applicants a JOIN careers c ON c.id = a.career_id";
        long total = count("SELECT count(*)" + from + where, p);
        p.addValue("limit", size).addValue("offset", (long) (page - 1) * size);
        List<Applicant> rows = jdbc.query("SELECT a.*, c.title AS job_title" + from + where
                + " ORDER BY a.created_at DESC, a.id LIMIT :limit OFFSET :offset", p, APPLICANT_ROW);
        return new PageImpl<>(rows, PageRequest.of(page - 1, size), total);
    }

    @Transactional(readOnly = true)
    public Resume resume(UUID applicantId) {
        return jdbc.query("SELECT resume_key, resume_name FROM career_applicants WHERE id = :id",
                        new MapSqlParameterSource("id", applicantId),
                        (rs, i) -> new String[]{rs.getString(1), rs.getString(2)})
                .stream().findFirst()
                .map(r -> new Resume(r[1], storage.downloadFile(r[0])))
                .orElseThrow(() -> new ResourceNotFoundException("applicantNotFound", applicantId));
    }

    @Transactional
    public void deleteApplicant(UUID applicantId) {
        MapSqlParameterSource p = new MapSqlParameterSource("id", applicantId);
        String key = jdbc.query("SELECT resume_key FROM career_applicants WHERE id = :id", p, (rs, i) -> rs.getString(1))
                .stream().findFirst().orElseThrow(() -> new ResourceNotFoundException("applicantNotFound", applicantId));
        jdbc.update("DELETE FROM career_applicants WHERE id = :id", p);
        cleanup.deleteAfterCommit(key);
    }

    // ── public ──────────────────────────────────────────────────────────

    /** Active openings whose deadline has not passed, soonest deadline first. */
    @Transactional(readOnly = true)
    public List<Career> open() {
        return jdbc.query(CAREER_SELECT + " WHERE c.is_active AND c.deadline >= current_date ORDER BY c.deadline, c.created_at DESC",
                new MapSqlParameterSource(), careerRow());
    }

    @Transactional(readOnly = true)
    public Career openOne(UUID id) {
        Career c = get(id);
        if (!c.status() || c.deadline().isBefore(LocalDate.now())) throw new ResourceNotFoundException("careerNotFound", id);
        return c;
    }

    @Transactional
    public Applicant apply(UUID careerId, ApplicationInput in, MultipartFile resume) {
        openOne(careerId);
        if (resume == null || resume.isEmpty()) throw new BadRequestException("resumeRequired");
        String original = resume.getOriginalFilename() == null ? "resume" : resume.getOriginalFilename();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!RESUME_EXTENSIONS.contains(ext) || resume.getSize() > RESUME_MAX_BYTES) throw new BadRequestException("invalidResume");
        String email = in.email().trim().toLowerCase(Locale.ROOT);
        Integer already = jdbc.queryForObject(
                "SELECT count(*) FROM career_applicants WHERE career_id = :career AND lower(email) = :email",
                new MapSqlParameterSource().addValue("career", careerId).addValue("email", email), Integer.class);
        if (already != null && already > 0) throw new BadRequestException("alreadyApplied");
        String key = storage.uploadFile(resume);
        UUID id = UUID.randomUUID();
        try {
            jdbc.update("""
                    INSERT INTO career_applicants (id, career_id, name, email, phone, cover_letter, resume_key, resume_name)
                    VALUES (:id, :career, :name, :email, :phone, :cover, :key, :file)
                    """, new MapSqlParameterSource()
                    .addValue("id", id).addValue("career", careerId).addValue("name", in.name().trim())
                    .addValue("email", email).addValue("phone", in.phone().trim())
                    .addValue("cover", blankToNull(trim(in.coverLetter())))
                    .addValue("key", key).addValue("file", clip(original, 255)));
        } catch (RuntimeException e) {
            cleanup.deleteAfterCommit(key);
            throw e;
        }
        return jdbc.query("SELECT a.*, c.title AS job_title FROM career_applicants a JOIN careers c ON c.id = a.career_id WHERE a.id = :id",
                new MapSqlParameterSource("id", id), APPLICANT_ROW).getFirst();
    }

    // ── helpers ─────────────────────────────────────────────────────────

    private static String careerWhere(String search, String status, MapSqlParameterSource p) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (search != null && !search.isBlank()) {
            where.append(" AND (c.title ILIKE :q ESCAPE '!' OR c.location ILIKE :q ESCAPE '!')");
            p.addValue("q", Util.toSearchPattern(search.trim()));
        }
        if ("active".equalsIgnoreCase(status)) where.append(" AND c.is_active");
        else if ("inactive".equalsIgnoreCase(status)) where.append(" AND NOT c.is_active");
        return where.toString();
    }

    private long count(String sql, MapSqlParameterSource p) {
        Long n = jdbc.queryForObject(sql, p, Long.class);
        return n == null ? 0 : n;
    }

    private static void set(StringBuilder set, MapSqlParameterSource p, String column, Object value) {
        set.append(", ").append(column).append(" = :").append(column);
        p.addValue(column, value);
    }

    private static String trim(String v) {
        return v == null ? "" : v.trim();
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v;
    }

    private static String clip(String v, int max) {
        return v.length() > max ? v.substring(v.length() - max) : v;
    }
}
