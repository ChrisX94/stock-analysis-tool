package idv.xchris.twstock.ai.prompt;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * ai_prompt_template：prompt 的可編輯部分，每次儲存新增一個版本（只新增、不覆蓋）。
 * 同一個 prompt_key 只會有一筆 is_active = true。
 */
@Entity
@Table(name = "ai_prompt_template",
        uniqueConstraints = @UniqueConstraint(name = "uk_key_version", columnNames = {"prompt_key", "version"}),
        indexes = @Index(name = "idx_key_active", columnList = "prompt_key, is_active"))
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiPromptTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "prompt_key", length = 50, nullable = false)
    private String promptKey;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "is_active", nullable = false)
    private Boolean active;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
