CREATE OR REPLACE TRIGGER trg_auditoria_stock_row
AFTER UPDATE OF stock_actual ON producto FOR EACH ROW
BEGIN
  INSERT INTO auditoria_movimientos
    (nivel_evento, tabla_afectada, tipo_operacion, id_producto, stock_anterior, stock_nuevo)
  VALUES ('FILA', 'PRODUCTO', 'UPDATE', :OLD.id_producto, :OLD.stock_actual, :NEW.stock_actual);
END;
/
CREATE OR REPLACE TRIGGER trg_log_productos_stmt
AFTER INSERT OR UPDATE OR DELETE ON producto
DECLARE
  v_operacion VARCHAR2(10);
BEGIN
  v_operacion := CASE WHEN INSERTING THEN 'INSERT' WHEN UPDATING THEN 'UPDATE' ELSE 'DELETE' END;
  INSERT INTO auditoria_movimientos (nivel_evento, tabla_afectada, tipo_operacion)
  VALUES ('SENTENCIA', 'PRODUCTO', v_operacion);
END;
/
