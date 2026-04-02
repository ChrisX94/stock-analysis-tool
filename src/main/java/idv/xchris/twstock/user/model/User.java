package idv.xchris.twstock.user.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @Column(name = "id")
    private Integer id;

    @Column(name = "username", length = 50)
    private String username;

    @Column(name = "email", length = 225)
    private String email;

    @Column(name = "telegram_id", length = 50)
    private String telegramId;

    @Column(name = "password_hash", length = 225 )
    private String passwordHash;

    @Column(name = "user_status")
    private byte userStatus;

    @Column(name = "created_at", updatable = false)
    private LocalDate createdAt;

    @Column(name = "updated_at")
    private LocalDate updatedAt;
    
}
