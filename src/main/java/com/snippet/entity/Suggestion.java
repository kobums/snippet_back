package com.snippet.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "suggestion_tb")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Suggestion {

    /** s_status — 접수 직후 */
    public static final String STATUS_PENDING = "PENDING";
    /** s_status — 관리자 답변 시 상태를 따로 고르지 않으면 */
    public static final String STATUS_COMPLETED = "COMPLETED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "s_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "s_user")
    private User user;

    @Column(name = "s_category", nullable = false, length = 20)
    private String category;

    @Column(name = "s_title", length = 200)
    private String title;

    @Column(name = "s_content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "s_status", nullable = false, length = 20)
    private String status;

    @Column(name = "s_answer", columnDefinition = "TEXT")
    private String answer;

    @Column(name = "s_answerdate")
    private LocalDateTime answerDate;

    @Column(name = "s_createdate", nullable = false, updatable = false)
    private LocalDateTime createDate;

    @PrePersist
    protected void onCreate() {
        this.createDate = LocalDateTime.now();
        if (this.status == null) this.status = STATUS_PENDING;
    }

    @Builder
    public Suggestion(User user, String category, String title, String content) {
        this.user = user;
        this.category = category;
        this.title = title;
        this.content = content;
    }

    public void answer(String answer, String status) {
        this.answer = answer;
        this.answerDate = LocalDateTime.now();
        this.status = status;
    }
}
