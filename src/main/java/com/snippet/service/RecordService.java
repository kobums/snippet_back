package com.snippet.service;

import com.snippet.dto.RecordAddRequestDto;
import com.snippet.dto.RecordDto;
import com.snippet.entity.Book;
import com.snippet.entity.Snippet;
import com.snippet.entity.User;
import com.snippet.exception.BadRequests;
import com.snippet.repository.BookRepository;
import com.snippet.repository.SnippetRepository;
import com.snippet.repository.UserRepository;
import com.snippet.util.MonthRange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecordService {

    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final SnippetRepository snippetRepository;

    @Transactional(readOnly = true)
    public List<RecordDto> findAllByUser(Long userId) {
        User user = findUser(userId);
        return snippetRepository.findByUserWithBook(user).stream()
                .map(RecordDto::from)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public RecordDto findById(Long id, Long userId) {
        return RecordDto.from(findOwned(id, userId));
    }

    @Transactional
    public Long create(Long userId, RecordAddRequestDto requestDto) {
        User user = findUser(userId);
        Book book = findBook(requestDto.getBookId());
        validateRelatedPage(requestDto.getRelatedPage(), book);

        Snippet record = Snippet.builder()
                .book(book)
                .user(user)
                .type(requestDto.getType())
                .text(requestDto.getText())
                .tag(requestDto.getTag())
                .relatedPage(defaultRelatedPage(requestDto.getRelatedPage(), book))
                .isPublic(Boolean.TRUE.equals(requestDto.getIsPublic()))
                .build();

        return snippetRepository.save(record).getId();
    }

    @Transactional
    public RecordDto update(Long id, Long userId, String type, String text, String tag, Integer relatedPage, Boolean isPublic) {
        Snippet record = findOwned(id, userId);
        validateRelatedPage(relatedPage, record.getBook());
        record.update(type, text, tag, relatedPage, isPublic);
        return RecordDto.from(record);
    }

    /**
     * 관련 페이지를 비워서 보내면 책의 마지막 페이지(totalPage)로 채운다.
     * 사용자가 페이지를 적지 않고 기록만 남기는 경우가 많아, 클라이언트마다 다르게
     * 막던 것을 서버 기본값으로 통일한다. totalPage 미등록(null/0) 책은 그대로 비워 둔다.
     */
    private static Integer defaultRelatedPage(Integer relatedPage, Book book) {
        if (relatedPage != null) {
            return relatedPage;
        }
        Integer totalPage = book.getTotalPage();
        return (totalPage != null && totalPage > 0) ? totalPage : null;
    }

    /**
     * 관련 페이지가 책 범위를 벗어나면 400.
     * 클라이언트별 폼 검증이 제각각이라(등록 모달엔 있고 수정·기록 페이지엔 누락)
     * 서버를 단일 검증 지점으로 둔다. totalPage 미등록(null/0) 책은 상한 검증 생략.
     */
    private static void validateRelatedPage(Integer relatedPage, Book book) {
        if (relatedPage == null) {
            return;
        }
        if (relatedPage < 0) {
            throw new IllegalArgumentException("관련 페이지는 0 이상이어야 합니다");
        }
        Integer totalPage = book.getTotalPage();
        if (totalPage != null && totalPage > 0 && relatedPage > totalPage) {
            throw new IllegalArgumentException(
                    "관련 페이지(" + relatedPage + "p)가 책 전체 페이지(" + totalPage + "p)를 초과합니다");
        }
    }

    @Transactional
    public void delete(Long id, Long userId) {
        findOwned(id, userId);
        snippetRepository.deleteById(id);
    }

    // 이 서비스의 사용자·책 not found 문구는 "… not found id: N" 이다 (응답 문구라 그대로 둔다)
    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found id: " + userId));
    }

    private Book findBook(Long bookId) {
        return bookRepository.findById(bookId)
                .orElseThrow(() -> new IllegalArgumentException("Book not found id: " + bookId));
    }

    /** 내 기록. 없으면 400 "Record not found", 남의 것이면 400 "Unauthorized". */
    private Snippet findOwned(Long id, Long userId) {
        Snippet record = snippetRepository.findById(id)
                .orElseThrow(BadRequests.notFound("Record", id));
        BadRequests.requireOwner(record.getUser(), userId);
        return record;
    }

    @Transactional(readOnly = true)
    public List<RecordDto> getRecordsByBook(Long bookId, Long userId, String type) {
        Book book = findBook(bookId);
        User user = findUser(userId);

        List<Snippet> records;
        if (type != null && !type.isEmpty()) {
            records = snippetRepository.findByBookAndUserAndTypeOrderByCreateDateDesc(book, user, type);
        } else {
            records = snippetRepository.findByBookAndUserOrderByCreateDateDesc(book, user);
        }

        return records.stream()
                .map(RecordDto::from)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<RecordDto> getMonthlyRecords(Long userId, String type, int year, int month) {
        User user = findUser(userId);

        MonthRange range = MonthRange.of(year, month);

        List<Snippet> records = (type != null && !type.isBlank())
                ? snippetRepository.findByUserAndTypeAndCreateDateBetweenOrderByCreateDateDesc(user, type, range.start(), range.end())
                : snippetRepository.findByUserAndCreateDateBetweenOrderByCreateDateDesc(user, range.start(), range.end());

        return records.stream()
                .map(RecordDto::from)
                .collect(Collectors.toList());
    }
}
