package com.krikbuzz.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "innings_summaries")
public class InningsSummary extends IdentityEntity {
    @OneToOne(fetch = FetchType.LAZY)
    private Innings innings;

    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> highlights;

    @CreationTimestamp
    @Setter(AccessLevel.NONE)
    private Instant createdAt;
}
