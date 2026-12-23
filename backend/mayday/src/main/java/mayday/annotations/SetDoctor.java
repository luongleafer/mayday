package mayday.annotations;


import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/**
 * Phụ trách đặt trường `mayday.ma_nguoi` trong database khi truy cập và chỉnh sửa template, section,...
 */
@Documented
@Target(ElementType.METHOD)
public @interface SetDoctor {
}
