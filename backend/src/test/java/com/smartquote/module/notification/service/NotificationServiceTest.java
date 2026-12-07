package com.smartquote.module.notification.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.notification.entity.Notification;
import com.smartquote.module.notification.mapper.NotificationMapper;
import com.smartquote.module.notification.vo.NotificationPageVO;
import com.smartquote.security.JwtUtil;
import com.smartquote.security.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationMapper notificationMapper;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        if (TableInfoHelper.getTableInfo(Notification.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                    Notification.class);
        }
        notificationService = new NotificationService(notificationMapper);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void shouldPageCurrentUserNotificationsWithUnreadCount() {
        loginAs(5L);
        when(notificationMapper.selectPage(any(), any())).thenAnswer(invocation -> {
            Page<Notification> page = invocation.getArgument(0);
            page.setRecords(List.of(notification(31L, 5L, 0)));
            page.setTotal(1);
            return page;
        });
        when(notificationMapper.selectCount(any())).thenReturn(3L);

        NotificationPageVO result = notificationService.page(0, 1, 10);

        assertThat(result.getRecords()).singleElement().satisfies(vo -> {
            assertThat(vo.getId()).isEqualTo(31L);
            assertThat(vo.getReadFlag()).isZero();
        });
        assertThat(result.getUnreadCount()).isEqualTo(3);
        assertThat(result.getTotal()).isEqualTo(1);
    }

    @Test
    void shouldRejectMarkingOthersNotification() {
        loginAs(5L);
        when(notificationMapper.selectById(31L)).thenReturn(notification(31L, 6L, 0));

        assertThatThrownBy(() -> notificationService.markRead(31L))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    @Test
    void shouldMarkReadAndAllRead() {
        loginAs(5L);
        Notification notification = notification(31L, 5L, 0);
        when(notificationMapper.selectById(31L)).thenReturn(notification);

        notificationService.markRead(31L);
        notificationService.markAllRead();

        assertThat(notification.getReadFlag()).isEqualTo(1);
        verify(notificationMapper).updateById(notification);
        verify(notificationMapper).update(any(), any());
    }

    private Notification notification(Long id, Long userId, int readFlag) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setUserId(userId);
        notification.setTitle("待审批提醒");
        notification.setContent("报价待审批");
        notification.setType("APPROVAL_TODO");
        notification.setBizType("QUOTATION");
        notification.setBizId(20L);
        notification.setReadFlag(readFlag);
        notification.setCreatedAt(LocalDateTime.now());
        return notification;
    }

    private void loginAs(Long userId) {
        UserContext.set(new JwtUtil.JwtPayload(userId, "user" + userId, "SALES", "jti",
                Instant.now().plusSeconds(60)));
    }
}
