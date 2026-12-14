package com.snippet.service;

import com.snippet.dto.CategoryStatsDto;
import com.snippet.dto.LibraryAddRequestDto;
import com.snippet.dto.MonthlyStatsDto;
import com.snippet.dto.ReadingInsightsDto;
import com.snippet.dto.UserBookDto;
import com.snippet.dto.YearlyStatsDto;
import com.snippet.entity.Book;
import com.snippet.entity.ReadingLog;
import com.snippet.entity.User;
import com.snippet.entity.UserBook;
import com.snippet.exception.BadRequests;
import com.snippet.repository.BookRepository;
import com.snippet.repository.UserBookRepository;
import com.snippet.repository.UserRepository;
import com.snippet.util.ClientDateTimeParser;
import com.snippet.util.MonthRange;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class UserBookService {

    private static final String UNKNOWN = "Unknown";
    /** 출판일을 끝내 못 찾은 책 (b_publicationdate는 예전 NOT NULL이라 채워 둔다) */
    private static final LocalDate UNKNOWN_PUBLICATION_DATE = LocalDate.of(1970, 1, 1);
    private static final DateTimeFormatter COMPACT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final BookRepository bookRepository;
    private final UserBookRepository userBookRepository;
    private final UserRepository userRepository;
    private final BookSearchService bookSearchService;
    private final ReadingLogService readingLogService;

    @Transactional(readOnly = true)
    public UserBookDto findById(Long id, Long userId) {
        return UserBookDto.from(findOwnedWithBook(id, userId));
    }

    @Transactional
    public Long create(Long userId, LibraryAddRequestDto request) {
        // isbn이 없으면 아래 orElseGet이 빈 ISBN 책을 만들어버린다 (두 번째부터는
        // uk_book_isbn 충돌로 500). find-or-create의 키가 없는 요청은 400으로 거부.
        if (request.getIsbn() == null || request.getIsbn().isBlank()) {
            throw new IllegalArgumentException("isbn은 필수입니다");
        }
        Book book = bookRepository.findByIsbn(request.getIsbn())
                .orElseGet(() -> bookRepository.save(newBook(request)));

        UserBook userBook = userBookRepository.findByUser_IdAndBook(userId, book)
                .orElseGet(() -> userBookRepository.save(newUserBook(userId, book, request)));

        return userBook.getId();
    }

    /** 처음 보는 ISBN — 요청 값으로 책을 만들고 빈 쪽수·출판일·분류는 ISBN 조회로 채운다. */
    private Book newBook(LibraryAddRequestDto request) {
        LocalDate pubDate = parsePubDate(request.getPubDate());
        int pages = (request.getTotalPage() != null) ? request.getTotalPage() : 0;
        // 분류는 검색 결과에 없어 새 책이면 항상 조회한다. 국립중앙도서관 검색 결과는 쪽수가 없고
        // 출판일도 연도뿐인 경우가 많아 같은 조회로 채운다 (YES24 상세 → ISBN 서지정보)
        String category = null;
        BookSearchService.IsbnLookup lookup =
                bookSearchService.lookupByIsbn(request.getIsbn()).orElse(null);
        if (lookup != null) {
            if (pages == 0 && lookup.totalPage() != null) {
                pages = lookup.totalPage();
            }
            if (pubDate == null) {
                pubDate = lookup.publicationDate();
            }
            category = lookup.category();
        }
        if (pubDate == null) {
            pubDate = UNKNOWN_PUBLICATION_DATE;
        }

        return Book.builder()
                .isbn(request.getIsbn())
                .title(request.getTitle() != null ? request.getTitle() : UNKNOWN)
                .author(firstAuthor(request.getAuthor()))
                .publisher(request.getPublisher() != null ? request.getPublisher() : "")
                .publicationDate(pubDate)
                .totalPage(pages)
                .coverUrl(request.getCoverUrl() != null ? request.getCoverUrl() : "")
                .affiliateUrl("")
                .category(category)
                .build();
    }

    private UserBook newUserBook(Long userId, Book book, LibraryAddRequestDto request) {
        LocalDateTime startDate = parseClientDateTimeOrNow(request.getStartDate());
        LocalDateTime endDate = parseClientDateTimeOrNow(request.getEndDate());

        User user = userRepository.findById(userId)
                .orElseThrow(BadRequests.notFound("User", userId));

        // wish 타입은 status를 none으로 강제, 그 외엔 요청값 또는 waiting 기본값
        String resolvedStatus;
        if (UserBook.TYPE_WISH.equals(request.getType())) {
            resolvedStatus = UserBook.STATUS_NONE;
        } else {
            resolvedStatus = request.getStatus() != null ? request.getStatus() : UserBook.STATUS_WAITING;
        }

        UserBook newUserBook = UserBook.builder()
                .user(user)
                .book(book)
                .type(request.getType() != null ? request.getType() : UserBook.TYPE_WISH)
                .status(resolvedStatus)
                .readPage(0)
                .startDate(startDate)
                .endDate(endDate)
                .build();
        // 대출은 기본 반납 기한 2주 자동 설정
        if (UserBook.TYPE_BORROW.equals(newUserBook.getType())) {
            newUserBook.updateReturnDate(defaultReturnDate());
        }
        return newUserBook;
    }

    /** "yyyyMMdd" 또는 "yyyy-MM-dd". 연도만 온 경우("2005") 등은 null — 호출 쪽이 ISBN 조회로 보완한다. */
    private static LocalDate parsePubDate(String pubDate) {
        if (pubDate == null || pubDate.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(pubDate, COMPACT_DATE);
        } catch (DateTimeParseException e) {
            try {
                return LocalDate.parse(pubDate);
            } catch (DateTimeParseException e2) {
                return null;
            }
        }
    }

    /** "저자: 홍길동, 옮긴이: …" → "홍길동" (콤마 앞 첫 사람). 비어 있으면 "Unknown". */
    private static String firstAuthor(String author) {
        if (author == null || author.trim().isEmpty()) {
            return UNKNOWN;
        }
        String[] parts = author.split(",");
        if (parts.length == 0) { // 콤마만 있는 값
            return UNKNOWN;
        }
        String firstPart = parts[0].trim();
        return firstPart.startsWith("저자:") ? firstPart.substring(3).trim() : firstPart;
    }

    /** 비었거나 형식이 틀리면 현재 시각 */
    private static LocalDateTime parseClientDateTimeOrNow(String value) {
        if (value != null && !value.isEmpty()) {
            try {
                return ClientDateTimeParser.parse(value);
            } catch (DateTimeParseException e) {
                // 아래 현재 시각
            }
        }
        return LocalDateTime.now();
    }

    private static LocalDateTime defaultReturnDate() {
        return LocalDateTime.now().plusDays(UserBook.DEFAULT_BORROW_DAYS);
    }

    @Caching(evict = {
        @CacheEvict(value = "monthlyStats", allEntries = true),
        @CacheEvict(value = "yearlyStats", key = "#userId"),
        @CacheEvict(value = "categoryStats", allEntries = true),
        @CacheEvict(value = "readingInsights", allEntries = true)
    })
    @Transactional
    public UserBookDto update(Long id, Long userId, String type, String status,
            Integer readPage, String startDateStr, String endDateStr, Integer rating, String returnDateStr) {
        UserBook userBook = findOwnedWithBook(id, userId);

        int previousReadPage = userBook.getReadPage();

        if (type != null) {
            userBook.updateType(type);
            // wish로 변경: status를 none으로 강제
            if (UserBook.TYPE_WISH.equals(type)) {
                userBook.updateStatus(UserBook.STATUS_NONE);
            }
            // 대출로 변경: 반납일이 없고 요청에도 없으면 기본 반납 기한 2주 설정
            if (UserBook.TYPE_BORROW.equals(type) && userBook.getReturnDate() == null && returnDateStr == null) {
                userBook.updateReturnDate(defaultReturnDate());
            }
        }
        if (status != null) {
            String previousStatus = userBook.getStatus();
            userBook.updateStatus(status);

            // 읽는중으로 새로 전환(대기/없음/중단/완독 → 읽는중)되면 시작일을 현재 시각으로 설정.
            // 프론트가 로컬에서 startDate=now 로 표시하므로 서버도 같은 규칙을 따라야 새로고침 후 값이 안 바뀐다.
            if (UserBook.STATUS_READING.equals(status)) {
                if (!UserBook.STATUS_READING.equals(previousStatus) || userBook.getStartDate() == null) {
                    userBook.updateStartDate(LocalDateTime.now());
                }
            }

            if (UserBook.STATUS_COMPLETED.equals(status) || UserBook.STATUS_DROPPED.equals(status)) {
                // 완독/중단으로 새로 전환되거나 완료일이 없을 때만 설정 (이미 완독한 책 재평가 시 완독일 보존)
                if (!status.equals(previousStatus) || userBook.getEndDate() == null) {
                    userBook.updateEndDate(LocalDateTime.now());
                }
                // 완독으로 새로 전환될 때만 readPage를 totalPage로 설정 (재평가 시 사용자 readPage 보존)
                if (UserBook.STATUS_COMPLETED.equals(status) && !status.equals(previousStatus)) {
                    Integer totalPage = userBook.getBook().getTotalPage();
                    if (totalPage != null) {
                        userBook.updateReadPage(totalPage);
                    }
                }
            }
        }
        if (readPage != null) userBook.updateReadPage(readPage);
        if (startDateStr != null) {
            userBook.updateStartDate(parseDateTime(startDateStr));
        }
        if (endDateStr != null) {
            userBook.updateEndDate(parseDateTime(endDateStr));
        }
        if (rating != null) userBook.updateRating(rating);
        if (returnDateStr != null) {
            userBook.updateReturnDate(returnDateStr.isBlank() ? null : parseDateTime(returnDateStr));
        }

        // 일별 읽은 페이지 집계용 로그. 요청에 readPage가 없는데 바뀌었다면 완독 전환으로 자동 설정된 것.
        readingLogService.record(userBook, previousReadPage, userBook.getReadPage(),
                readPage != null ? ReadingLog.SOURCE_MANUAL : ReadingLog.SOURCE_COMPLETE);

        return UserBookDto.from(userBook);
    }

    @Caching(evict = {
        @CacheEvict(value = "monthlyStats", allEntries = true),
        @CacheEvict(value = "yearlyStats", allEntries = true),
        @CacheEvict(value = "categoryStats", allEntries = true),
        @CacheEvict(value = "readingInsights", allEntries = true)
    })
    @Transactional
    public void delete(Long id, Long userId) {
        UserBook userBook = userBookRepository.findById(id)
                .orElseThrow(BadRequests.notFound("UserBook", id));
        BadRequests.requireOwner(userBook.getUser(), userId);
        userBookRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<UserBookDto> getUserBooks(Long userId) {
        return userBookRepository.findByUser_Id(userId).stream()
                .map(UserBookDto::from)
                .collect(Collectors.toList());
    }

    /**
     * 페이지네이션 지원 - 최신순 정렬
     */
    @Transactional(readOnly = true)
    public List<UserBookDto> getUserBooksPaginated(Long userId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return userBookRepository.findByUser_IdPaginatedWithBook(userId, pageable).stream()
                .map(UserBookDto::from)
                .collect(Collectors.toList());
    }

    /**
     * 해당 월에 활동이 있는 책 조회 (활동 기간 겹침 방식)
     *
     * - reading/completed/dropped: startDate ~ endDate 가 해당 월과 겹치면 포함
     * - waiting: createDate가 해당 월 안에 있으면 포함
     */
    @Transactional(readOnly = true)
    public List<UserBookDto> getUserBooksByMonth(Long userId, int year, int month) {
        MonthRange range = MonthRange.of(year, month);

        // 활동 기간이 겹치는 책 (reading/completed/dropped)
        List<UserBook> overlapping = userBookRepository.findByUser_IdAndDateOverlap(userId, range.start(), range.end());

        // 해당 월에 생성된 대기중 책
        List<UserBook> waitingInMonth = userBookRepository.findByUser_IdAndWaitingInMonth(userId, range.start(), range.end());

        return Stream.concat(overlapping.stream(), waitingInMonth.stream())
                .distinct()
                .map(UserBookDto::from)
                .collect(Collectors.toList());
    }

    /**
     * 대시보드 진행 탭용 책 조회
     * - waiting, reading: 날짜 무관 전체 조회
     * - completed: 해당 월의 완독만 조회
     */
    @Transactional(readOnly = true)
    public List<UserBookDto> getProgressBooks(Long userId, int year, int month) {
        MonthRange range = MonthRange.of(year, month);

        return userBookRepository.findProgressBooks(userId, range.start(), range.end()).stream()
                .map(UserBookDto::from)
                .collect(Collectors.toList());
    }

    private LocalDateTime parseDateTime(String dateStr) {
        try {
            return ClientDateTimeParser.parse(dateStr);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date format: " + dateStr);
        }
    }

    /** 책까지 함께 읽은 내 서재 항목. 없으면 400 "UserBook not found", 남의 것이면 400 "Unauthorized". */
    private UserBook findOwnedWithBook(Long id, Long userId) {
        UserBook userBook = userBookRepository.findByIdWithBook(id)
                .orElseThrow(BadRequests.notFound("UserBook", id));
        BadRequests.requireOwner(userBook.getUser(), userId);
        return userBook;
    }

    // ==================== 통계 메서드 ====================

    /**
     * 월별 통계 조회 (통합 쿼리 사용 - 3회 → 1회)
     * 캐시 적용: 같은 사용자/연도 조합은 1시간 동안 캐시
     */
    @Cacheable(value = "monthlyStats", key = "#userId + '_' + #year")
    @Transactional(readOnly = true)
    public List<MonthlyStatsDto> getMonthlyStats(Long userId, int year) {
        // 1~12월 초기화
        Map<Integer, MonthlyStatsDto> statsMap = new HashMap<>();
        for (int i = 1; i <= 12; i++) {
            statsMap.put(i, new MonthlyStatsDto(i, 0, 0, new HashMap<>()));
        }

        // 통합 쿼리로 한 번에 조회 (월별 완료 권수 + 페이지 수 + 카테고리별 권수)
        // 결과: [month, completedCount, totalPages, category, categoryCount]
        List<Object[]> results = userBookRepository.findMonthlyStatsIntegrated(userId, year);

        // 월별로 집계된 데이터를 먼저 초기화
        Map<Integer, Integer> monthCompletedMap = new HashMap<>();
        Map<Integer, Long> monthPagesMap = new HashMap<>();

        for (Object[] row : results) {
            int month = (int) row[0];
            int completedCount = ((Long) row[1]).intValue();
            long totalPages = row[2] != null ? ((Number) row[2]).longValue() : 0;
            String category = (String) row[3];
            int categoryCount = ((Long) row[4]).intValue();

            // 월별 완료 권수와 페이지는 카테고리별로 중복 집계되므로,
            // 카테고리 null 체크 없이 합산 (카테고리별로 나뉜 값들의 합)
            monthCompletedMap.merge(month, completedCount, (a, b) -> a + b);
            monthPagesMap.merge(month, totalPages, (a, b) -> a + b);

            // 카테고리별 권수 저장
            if (category != null) {
                statsMap.get(month).getCategoryCount().put(category, categoryCount);
            }
        }

        // 월별 집계값 설정
        monthCompletedMap.forEach((month, count) -> {
            statsMap.get(month).setCompletedCount(count);
        });
        monthPagesMap.forEach((month, pages) -> {
            statsMap.get(month).setTotalPages(pages.intValue());
        });

        return new ArrayList<>(statsMap.values()).stream()
                .sorted(Comparator.comparingInt(MonthlyStatsDto::getMonth))
                .collect(Collectors.toList());
    }

    /**
     * 연도별 통계 조회
     * 캐시 적용: 사용자별로 캐시
     */
    @Cacheable(value = "yearlyStats", key = "#userId")
    @Transactional(readOnly = true)
    public List<YearlyStatsDto> getYearlyStats(Long userId) {
        List<Object[]> results = userBookRepository.findYearlyStats(userId);
        return results.stream()
                .map(row -> new YearlyStatsDto(
                        (int) row[0],
                        ((Long) row[1]).intValue(),
                        row[2] != null ? ((Number) row[2]).intValue() : 0
                ))
                .collect(Collectors.toList());
    }

    /**
     * 카테고리별 통계 조회
     * 캐시 적용: 같은 사용자/연도 조합은 캐시
     */
    @Cacheable(value = "categoryStats", key = "#userId + '_' + #year")
    @Transactional(readOnly = true)
    public List<CategoryStatsDto> getCategoryStats(Long userId, int year) {
        List<Object[]> results = userBookRepository.findCategoryStats(userId, year);
        return results.stream()
                .map(row -> {
                    String category = (String) row[0];
                    int totalCount = ((Long) row[1]).intValue();
                    int completedCount = ((Long) row[2]).intValue();
                    double completionRate = totalCount > 0 ? (completedCount * 100.0 / totalCount) : 0.0;
                    return new CategoryStatsDto(category, totalCount, completedCount, completionRate);
                })
                .collect(Collectors.toList());
    }

    /**
     * 독서 인사이트 조회
     * 캐시 적용: 같은 사용자/연도 조합은 캐시
     */
    @Cacheable(value = "readingInsights", key = "#userId + '_' + #year")
    @Transactional(readOnly = true)
    public ReadingInsightsDto getReadingInsights(Long userId, int year) {
        Double avgDays = userBookRepository.findAverageReadingDays(userId, year);

        // 가장 많이 읽은 장르
        List<CategoryStatsDto> categoryStats = getCategoryStats(userId, year);
        String topCategory = categoryStats.stream()
                .max(Comparator.comparingInt(CategoryStatsDto::getCompletedCount))
                .map(CategoryStatsDto::getCategory)
                .orElse("없음");

        // 최장 독서 기록
        Pageable pageable = PageRequest.of(0, 1);
        List<UserBook> longestBooks = userBookRepository.findLongestReadingBookWithBook(userId, year, pageable);
        int longestDays = 0;
        String longestBook = "없음";
        if (!longestBooks.isEmpty()) {
            UserBook book = longestBooks.get(0);
            longestDays = (int) ChronoUnit.DAYS.between(book.getStartDate(), book.getEndDate());
            longestBook = book.getBook().getTitle();
        }

        return new ReadingInsightsDto(
                avgDays != null ? avgDays : 0.0,
                topCategory,
                longestDays,
                longestBook
        );
    }
}
