package vn.polycafe.crud;
import java.nio.file.*;import java.util.*;import java.util.stream.*;
import org.junit.jupiter.params.ParameterizedTest;import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.web.bind.annotation.RequestMapping;
import static org.mockito.Mockito.*;import static org.junit.jupiter.api.Assertions.*;
/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
class ResourceControllersUnitTest {
 // Nguồn tham số TC25: lấy 39 lớp controller CRUD; không phải testcase riêng.
 static Stream<String> controllers() throws Exception {try(var files=Files.list(Path.of("src/main/java/vn/polycafe/crud/controllers"))){return files.filter(p->p.toString().endsWith(".java")).map(p->"vn.polycafe.crud.controllers."+p.getFileName().toString().replace(".java","")).sorted().toList().stream();}}
 // TC25: mỗi controller dùng đúng tên bảng khi gọi list/get; không kiểm tra HTTP hoặc quyền.
 @ParameterizedTest @MethodSource("controllers") void listAndDetailUseTheirOwnTable(String name) throws Exception {
  var type=Class.forName(name);String route=type.getAnnotation(RequestMapping.class).value()[0];String table=route.substring(route.lastIndexOf('/')+1).replace('-','_');
  var service=mock(CrudService.class);var controller=(BaseCrudController)type.getConstructor(CrudService.class).newInstance(service);
  var result=List.<Map<String,Object>>of(Map.of("name","Sample"));when(service.list(table,null,10,null)).thenReturn(result);assertSame(result,controller.list(null,10,null));verify(service).list(table,null,10,null);
  UUID id=UUID.randomUUID();var detail=Map.<String,Object>of("id",id);when(service.get(table,id,null)).thenReturn(detail);assertSame(detail,controller.get(id,null));verify(service).get(table,id,null);
 }
}