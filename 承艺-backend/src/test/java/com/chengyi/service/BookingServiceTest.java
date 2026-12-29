package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.dto.BookingSlotRequest;
import com.chengyi.dto.BookingSlotVO;
import com.chengyi.dto.BookingVO;
import com.chengyi.dto.CreateBookingRequest;
import com.chengyi.entity.Booking;
import com.chengyi.entity.BookingSlot;
import com.chengyi.entity.User;
import com.chengyi.mapper.BookingMapper;
import com.chengyi.mapper.BookingSlotMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.security.CurrentUser;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock private BookingSlotMapper slotMapper;
    @Mock private BookingMapper bookingMapper;
    @Mock private UserMapper userMapper;
    @Mock private MasterService masterService;
    @Mock private ApplicationEventPublisher eventPublisher;
    @InjectMocks private BookingService bookingService;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Booking.class);
    }

    @Test
    void createBookingRejectsExistingBookingBeforeIncreasingCapacity() {
        BookingSlot slot = futureSlot();
        prepareBookableSlot(slot);
        when(bookingMapper.selectCount(any())).thenReturn(1L);

        BizException error = assertThrows(BizException.class,
                () -> bookingService.createBooking(9L, new CreateBookingRequest(slot.getId(), "再次预约")));

        assertEquals(409, error.getCode());
        assertEquals("已预约过该时段，请勿重复下单", error.getMessage());
        verify(slotMapper, never()).increaseBooked(any());
        verify(bookingMapper, never()).insert(any(Booking.class));
    }

    @Test
    void createBookingRejectsFullSlotWhenAtomicCapacityUpdateFails() {
        BookingSlot slot = futureSlot();
        prepareBookableSlot(slot);
        when(bookingMapper.selectCount(any())).thenReturn(0L);
        when(slotMapper.increaseBooked(slot.getId())).thenReturn(0);

        BizException error = assertThrows(BizException.class,
                () -> bookingService.createBooking(9L, new CreateBookingRequest(slot.getId(), null)));

        assertEquals(409, error.getCode());
        assertEquals("该时段已约满，请选择其他时段", error.getMessage());
        InOrder order = inOrder(slotMapper, bookingMapper);
        order.verify(slotMapper).lockSlot(slot.getId());
        order.verify(bookingMapper).selectCount(any());
        order.verify(slotMapper).increaseBooked(slot.getId());
        verify(bookingMapper, never()).insert(any(Booking.class));
    }

    @Test
    void createBookingMapsUniqueConstraintViolationToDuplicateConflict() {
        BookingSlot slot = futureSlot();
        prepareBookableSlot(slot);
        when(bookingMapper.selectCount(any())).thenReturn(0L);
        when(slotMapper.increaseBooked(slot.getId())).thenReturn(1);
        doThrow(new DuplicateKeyException("Duplicate entry for key 'uk_user_slot'"))
                .when(bookingMapper).insert(any(Booking.class));

        BizException error = assertThrows(BizException.class,
                () -> bookingService.createBooking(9L, new CreateBookingRequest(slot.getId(), null)));

        assertEquals(409, error.getCode());
        assertEquals("已预约过该时段，请勿重复下单", error.getMessage());
        verify(slotMapper).increaseBooked(slot.getId());
    }

    @Test
    void updateSlotLocksMasterThenSlotAndUpdatesOnlyEditableFields() {
        BookingSlot slot = futureSlot();
        slot.setBooked(1);
        BookingSlotRequest request = new BookingSlotRequest(slot.getSlotDate(), slot.getStartTime(),
                slot.getEndTime(), 2);
        when(slotMapper.lockSlot(slot.getId())).thenReturn(slot);

        BookingSlotVO result = bookingService.updateSlot(slot.getId(),
                new CurrentUser(slot.getMasterUserId(), "MASTER"), request);

        InOrder order = inOrder(slotMapper);
        order.verify(slotMapper).lockMaster(slot.getMasterUserId());
        order.verify(slotMapper).lockSlot(slot.getId());
        order.verify(slotMapper).updateEditableFields(slot.getId(), request.slotDate(),
                request.startTime(), request.endTime(), request.capacity());
        verify(slotMapper, never()).updateById(any(BookingSlot.class));
        verify(slotMapper, never()).selectById(any());
        assertEquals(1, result.booked());
        assertEquals(2, result.capacity());
    }

    @Test
    void updateSlotValidatesCapacityAgainstLockedSlot() {
        BookingSlot slot = futureSlot();
        slot.setBooked(2);
        slot.setCapacity(3);
        BookingSlotRequest request = new BookingSlotRequest(slot.getSlotDate(), slot.getStartTime(),
                slot.getEndTime(), 1);
        when(slotMapper.lockSlot(slot.getId())).thenReturn(slot);

        BizException error = assertThrows(BizException.class, () -> bookingService.updateSlot(
                slot.getId(), new CurrentUser(slot.getMasterUserId(), "MASTER"), request));

        assertEquals(409, error.getCode());
        assertEquals("容量不能小于当前已预约人数", error.getMessage());
        verify(slotMapper, never()).updateEditableFields(any(), any(), any(), any(), any());
        verify(slotMapper, never()).updateById(any(BookingSlot.class));
    }

    @Test
    void anotherMasterCannotConfirmOrCompleteBooking() {
        Booking booking = booking(BookingService.PENDING);
        BookingSlot slot = futureSlot();
        when(bookingMapper.selectById(booking.getId())).thenReturn(booking);
        when(slotMapper.selectById(slot.getId())).thenReturn(slot);
        CurrentUser anotherMaster = new CurrentUser(21L, "MASTER");

        BizException confirmError = assertThrows(BizException.class,
                () -> bookingService.confirm(booking.getId(), anotherMaster));
        BizException completeError = assertThrows(BizException.class,
                () -> bookingService.complete(booking.getId(), anotherMaster));

        assertEquals(403, confirmError.getCode());
        assertEquals(403, completeError.getCode());
        verify(bookingMapper, never()).update(any(), any());
    }

    @Test
    void confirmRejectsBookingThatIsNoLongerPending() {
        Booking booking = booking(BookingService.CANCELLED);
        BookingSlot slot = futureSlot();
        when(bookingMapper.selectById(booking.getId())).thenReturn(booking);
        when(slotMapper.selectById(slot.getId())).thenReturn(slot);
        when(bookingMapper.update(any(), any())).thenReturn(0);

        BizException error = assertThrows(BizException.class,
                () -> bookingService.confirm(booking.getId(), new CurrentUser(20L, "MASTER")));

        assertEquals(409, error.getCode());
        assertEquals("仅待确认预约可以确认", error.getMessage());
    }

    @Test
    void completeRejectsBookingThatIsNotConfirmed() {
        Booking booking = booking(BookingService.PENDING);
        BookingSlot slot = futureSlot();
        when(bookingMapper.selectById(booking.getId())).thenReturn(booking);
        when(slotMapper.selectById(slot.getId())).thenReturn(slot);
        when(bookingMapper.update(any(), any())).thenReturn(0);

        BizException error = assertThrows(BizException.class,
                () -> bookingService.complete(booking.getId(), new CurrentUser(20L, "MASTER")));

        assertEquals(409, error.getCode());
        assertEquals("仅已确认预约可以完成", error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {BookingService.PENDING, BookingService.CONFIRMED})
    void cancelAllowsPendingAndConfirmedBookingAndReleasesCapacity(String status) {
        Booking booking = booking(status);
        BookingSlot slot = futureSlot();
        when(bookingMapper.selectById(booking.getId())).thenReturn(booking);
        when(slotMapper.selectById(slot.getId())).thenReturn(slot);
        when(bookingMapper.update(any(), any())).thenReturn(1);
        when(slotMapper.selectBatchIds(any())).thenReturn(List.of(slot));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(
                user(9L, "学习者", "LEARNER"), user(20L, "传承人", "MASTER")));

        BookingVO result = bookingService.cancel(booking.getId(), new CurrentUser(9L, "LEARNER"));

        assertEquals(booking.getId(), result.id());
        verify(bookingMapper).update(any(), any());
        verify(slotMapper).decreaseBooked(slot.getId());
    }

    @ParameterizedTest
    @ValueSource(strings = {BookingService.COMPLETED, BookingService.CANCELLED})
    void cancelRejectsTerminalStatusWithoutReleasingCapacity(String status) {
        Booking booking = booking(status);
        BookingSlot slot = futureSlot();
        when(bookingMapper.selectById(booking.getId())).thenReturn(booking);
        when(slotMapper.selectById(slot.getId())).thenReturn(slot);
        when(bookingMapper.update(any(), any())).thenReturn(0);

        BizException error = assertThrows(BizException.class,
                () -> bookingService.cancel(booking.getId(), new CurrentUser(9L, "LEARNER")));

        assertEquals(409, error.getCode());
        assertEquals("当前状态不能取消", error.getMessage());
        verify(slotMapper, never()).decreaseBooked(any());
    }

    private void prepareBookableSlot(BookingSlot slot) {
        when(slotMapper.lockSlot(slot.getId())).thenReturn(slot);
        when(userMapper.selectById(slot.getMasterUserId()))
                .thenReturn(user(slot.getMasterUserId(), "传承人", "MASTER"));
    }

    private BookingSlot futureSlot() {
        BookingSlot slot = new BookingSlot();
        slot.setId(10L);
        slot.setMasterUserId(20L);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(11, 0));
        slot.setCapacity(1);
        slot.setBooked(0);
        return slot;
    }

    private Booking booking(String status) {
        Booking booking = new Booking();
        booking.setId(1L);
        booking.setUserId(9L);
        booking.setSlotId(10L);
        booking.setStatus(status);
        return booking;
    }

    private User user(Long id, String nickname, String role) {
        User user = new User();
        user.setId(id);
        user.setNickname(nickname);
        user.setRole(role);
        user.setStatus("ACTIVE");
        return user;
    }
}
