package pe.indumotos.application.ventas;

import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdjuntosVentaService {
 public record Adjunto(long id,String nombre,String tipo,long tamano) {}
 public record Archivo(String nombre,String tipo,byte[] contenido) {}
 private final JdbcTemplate jdbc;
 private final RegistroVentasService registros;
 public AdjuntosVentaService(JdbcTemplate jdbc,RegistroVentasService registros){this.jdbc=jdbc;this.registros=registros;}
 public List<Adjunto> listar(long id,String actor){registros.detalle(id,actor);return metadata(id);}
 private List<Adjunto> metadata(long id){return jdbc.query("SELECT id_adjunto,nombre,tipo,octet_length(contenido) FROM registro_venta_adjunto WHERE id_registro=? ORDER BY id_adjunto",(r,n)->new Adjunto(r.getLong(1),r.getString(2),r.getString(3),r.getLong(4)),id);}
 public Archivo descargar(long registro,long adjunto,String actor){
  registros.detalle(registro,actor);
  var filas=jdbc.query("SELECT nombre,tipo,contenido FROM registro_venta_adjunto WHERE id_registro=? AND id_adjunto=?",(r,n)->new Archivo(r.getString(1),r.getString(2),r.getBytes(3)),registro,adjunto);
  if(filas.isEmpty())throw error("Archivo no encontrado.",HttpStatus.NOT_FOUND);return filas.getFirst();
 }
 @Transactional
 public RegistroVentasService.Registro guardar(Long id,RegistroVentasService.Entrada entrada,List<Long> conservar,List<MultipartFile> archivos,String actor){
  var retenidos=conservar==null?List.<Long>of():conservar;
  var nuevos=archivos==null?List.<MultipartFile>of():archivos;
  if(retenidos.size()+nuevos.size()>4||new HashSet<>(retenidos).size()!=retenidos.size())throw error("Puedes adjuntar como máximo 4 archivos.",HttpStatus.BAD_REQUEST);
  if(id==null&&!retenidos.isEmpty())throw error("Los adjuntos no pertenecen a este registro.",HttpStatus.BAD_REQUEST);
  if(id!=null){
   registros.detalle(id,actor);
   jdbc.queryForObject("SELECT id_registro FROM registro_venta_comercial WHERE id_registro=? FOR UPDATE",Long.class,id);
   var existentes=metadata(id).stream().map(Adjunto::id).toList();
   if(!existentes.containsAll(retenidos))throw error("Los adjuntos no pertenecen a este registro.",HttpStatus.BAD_REQUEST);
  }
  var validados=nuevos.stream().map(this::validar).toList();
  var registro=registros.guardar(id,entrada,actor);
  // Reintentar el mismo envío conserva los adjuntos ya guardados y evita duplicarlos.
  if(id==null&&!metadata(registro.id()).isEmpty())return registro;
  for(var actual:metadata(registro.id()))if(!retenidos.contains(actual.id()))jdbc.update("DELETE FROM registro_venta_adjunto WHERE id_adjunto=? AND id_registro=?",actual.id(),registro.id());
  for(var archivo:validados)jdbc.update("INSERT INTO registro_venta_adjunto(id_registro,nombre,tipo,contenido) VALUES(?,?,?,?)",registro.id(),archivo.nombre(),archivo.tipo(),archivo.contenido());
  return registro;
 }
 Archivo validar(MultipartFile f){
  if(f==null||f.isEmpty()||f.getSize()>5*1024*1024)throw error("Cada archivo debe pesar como máximo 5 MB y no estar vacío.",HttpStatus.BAD_REQUEST);
  String nombre=Optional.ofNullable(f.getOriginalFilename()).orElse("comprobante").replaceAll("[\\\\/\\p{Cntrl}]","_");
  if(nombre.length()>180)nombre=nombre.substring(nombre.length()-180);
  try{
   byte[] bytes=f.getBytes();String tipo;
   if("application/pdf".equals(f.getContentType())&&bytes.length>5&&new String(bytes,0,5,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-"))tipo="application/pdf";
   else {
    try(var flujo=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))){
     var readers=ImageIO.getImageReaders(flujo);if(!readers.hasNext())throw new IOException();
     var reader=readers.next();try{
      reader.setInput(flujo);String formato=reader.getFormatName().toLowerCase(Locale.ROOT);
      if(!Set.of("png","jpeg","jpg").contains(formato)||(long)reader.getWidth(0)*reader.getHeight(0)>20000000)throw new IOException();
      tipo=formato.equals("png")?"image/png":"image/jpeg";
      var salida=new ByteArrayOutputStream();ImageIO.write(reader.read(0),formato.equals("png")?"png":"jpg",salida);bytes=salida.toByteArray();
      if(bytes.length>5*1024*1024)throw new IOException();
     }finally{reader.dispose();}
    }
   }
   return new Archivo(nombre,tipo,bytes);
  }catch(IOException|RuntimeException ex){throw error("Sube imágenes JPG, PNG o documentos PDF válidos, de hasta 5 MB.",HttpStatus.BAD_REQUEST);}
 }
 private static ResponseStatusException error(String mensaje,HttpStatus estado){return new ResponseStatusException(estado,mensaje);}
}
