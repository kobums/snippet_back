package com.snippet.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "userbook_tb", uniqueConstraints = {
        @UniqueConstraint(name = "uk_userbook_user_book", columnNames = { "ub_user", "ub_book" })
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserBook {

    /** ub_type — 소유 상태 (그 밖에 have·return) */
    public static final String TYPE_WISH = "wish";
    public static final String TYPE_BORROW = "borrow";

    /** ub_status — 독서 상태. none은 wish 전용 */
    public static final String STATUS_NONE = "none";
    public static final String STATUS_WAITING = "waiting";
    public static final String STATUS_READING = "reading";
    public static final String STATUS_COMPLETED = "completed";
    public static final String STATUS_DROPPED = "dropped";

    /** 대출(borrow) 기본 반납 기한 (V26 백필도 같은 값) */
    public static final int DEFAULT_BORROW_DAYS = 14;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ub_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ub_user", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ub_book", nullable = false)
    private Book book;

    @Column(name = "ub_type", nullable = false, length = 20)
    private String type;

    @Column(name = "ub_status", nullable = false, length = 20)
    private String status;

    @Column(name = "ub_readpage", nullable = false)
    private Integer readPage;

    @Column(name = "ub_rating")
    private Integer rating;

    @Column(name = "ub_returndate")
    private LocalDateTime returnDate;

    @Column(name = "ub_createdate", nullable = false, updatable = false)
    private LocalDateTime createDate;

    @Column(name = "ub_updatedate", nullable = false)
    private LocalDateTime updateDate;

    @Column(name = "ub_startdate", nullable = false)
    private LocalDateTime startDate;

    @Column(name = "ub_enddate", nullable = false)
    private LocalDateTime endDate;

    @PrePersist
    protected void onCreate() {
        this.createDate = LocalDateTime.now();
        this.updateDate = LocalDateTime.now();
        if (this.type == null)
            this.type = TYPE_WISH;
        // wish 타입은 status를 none으로, 그 외엔 waiting 기본값
        if (this.status == null) {
            this.status = TYPE_WISH.equals(this.type) ? STATUS_NONE : STATUS_WAITING;
        }
        if (this.readPage == null)
            this.readPage = 0;
        if (this.startDate == null)
            this.startDate = LocalDateTime.now();
        if (this.endDate == null)
            this.endDate = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updateDate = LocalDateTime.now();
    }

    @Builder
    public UserBook(User user, Book book, String type, String status, Integer readPage, LocalDateTime startDate,
            LocalDateTime endDate) {
        this.user = user;
        this.book = book;
        this.type = type;
        this.status = status;
        this.readPage = readPage;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public void updateType(String type) {
        this.type = type;
    }

    public void updateStatus(String status) {
        this.status = status;
    }

    public void updateReadPage(Integer readPage) {
        this.readPage = readPage;
    }

    public void updateStartDate(LocalDateTime startDate) {
        this.startDate = startDate;
    }

    public void updateEndDate(LocalDateTime endDate) {
        this.endDate = endDate;
    }

    public void updateRating(Integer rating) {
        this.rating = rating;
    }

    public void updateReturnDate(LocalDateTime returnDate) {
        this.returnDate = returnDate;
    }
}
