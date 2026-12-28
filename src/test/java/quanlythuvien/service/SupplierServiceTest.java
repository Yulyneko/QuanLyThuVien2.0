package quanlythuvien.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.SupplierDao;
import quanlythuvien.error.LibraryException;
import quanlythuvien.model.Supplier;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("SupplierService - kiem tra va luu nha cung cap")
class SupplierServiceTest {

    private SupplierDao supplierDao;
    private SupplierService service;

    @BeforeEach
    void setUp() {
        supplierDao = mock(SupplierDao.class);
        service = new SupplierService(supplierDao);
    }

    @Test
    @DisplayName("create trim du lieu va luu qua DAO")
    void create_Valid_TrimsAndInserts() {
        when(supplierDao.insert(any(Supplier.class))).thenReturn("SUP123");

        String id = service.create(new Supplier(null, "  Nhà sách Trẻ  ",
                "  0901  ", "", " sales@tre.vn "));

        assertThat(id).isEqualTo("SUP123");
        verify(supplierDao).insert(new Supplier(null, "Nhà sách Trẻ", "0901", null,
                "sales@tre.vn"));
    }

    @Test
    @DisplayName("create thieu ten bi tu choi")
    void create_BlankName_Rejected() {
        Supplier input = new Supplier(null, "   ", null, null, null);

        assertThatThrownBy(() -> service.create(input))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Tên nhà cung cấp không được để trống");
        verify(supplierDao, never()).insert(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"khong-co-a-cong", "a@b", "a b@c.com", "@c.com"})
    @DisplayName("create email sai dinh dang bi tu choi")
    void create_InvalidEmail_Rejected(String email) {
        Supplier input = new Supplier(null, "Nhà sách Trẻ", null, null, email);

        assertThatThrownBy(() -> service.create(input))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Email không hợp lệ");
        verify(supplierDao, never()).insert(any());
    }

    @Test
    @DisplayName("create khong bat buoc email")
    void create_NoEmail_Accepted() {
        when(supplierDao.insert(any(Supplier.class))).thenReturn("SUP123");

        service.create(new Supplier(null, "Nhà sách Trẻ", null, null, "   "));

        verify(supplierDao).insert(new Supplier(null, "Nhà sách Trẻ", null, null, null));
    }

    @Test
    @DisplayName("update nha cung cap khong ton tai bi tu choi")
    void update_UnknownId_Rejected() {
        when(supplierDao.findById("SUP404")).thenReturn(Optional.empty());
        Supplier input = new Supplier("SUP404", "Nhà sách Trẻ", null, null, null);

        assertThatThrownBy(() -> service.update(input))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Không tìm thấy nhà cung cấp");
        verify(supplierDao, never()).update(any());
    }

    @Test
    @DisplayName("update hop le goi DAO")
    void update_Valid_CallsDao() {
        Supplier existing = new Supplier("SUP1", "Tên cũ", null, null, null);
        when(supplierDao.findById("SUP1")).thenReturn(Optional.of(existing));

        service.update(new Supplier(" SUP1 ", " Tên mới ", null, null, null));

        verify(supplierDao).update(new Supplier("SUP1", "Tên mới", null, null, null));
    }

    @Test
    @DisplayName("delete chan khi nha cung cap con don mua")
    void delete_WithOrders_Rejected() {
        when(supplierDao.findById("SUP1"))
                .thenReturn(Optional.of(new Supplier("SUP1", "Nhà sách Trẻ", null, null, null)));
        when(supplierDao.countOrders("SUP1")).thenReturn(2);

        assertThatThrownBy(() -> service.delete("SUP1"))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("đang có đơn mua");
        verify(supplierDao, never()).delete("SUP1");
    }

    @Test
    @DisplayName("delete nha cung cap khong co don mua thanh cong")
    void delete_NoOrders_Deletes() {
        when(supplierDao.findById("SUP1"))
                .thenReturn(Optional.of(new Supplier("SUP1", "Nhà sách Trẻ", null, null, null)));
        when(supplierDao.countOrders("SUP1")).thenReturn(0);

        service.delete("SUP1");

        verify(supplierDao).delete("SUP1");
    }

    @Test
    @DisplayName("delete bat loi FK thanh LibraryException")
    void delete_ForeignKeyRace_Rejected() {
        when(supplierDao.findById("SUP1"))
                .thenReturn(Optional.of(new Supplier("SUP1", "Nhà sách Trẻ", null, null, null)));
        when(supplierDao.countOrders("SUP1")).thenReturn(0);
        SQLIntegrityConstraintViolationException sql =
                new SQLIntegrityConstraintViolationException("fk_po_supplier");
        doThrow(new DataAccessException("Không xoá được nhà cung cấp", sql))
                .when(supplierDao).delete("SUP1");

        assertThatThrownBy(() -> service.delete("SUP1"))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("đang có đơn mua");
    }

    @Test
    @DisplayName("findById bo qua id rong")
    void findById_Blank_ReturnsEmpty() {
        assertThat(service.findById("   ")).isEmpty();
        verify(supplierDao, never()).findById(any());
    }
}
