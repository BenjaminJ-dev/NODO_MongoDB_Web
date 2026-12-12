-- No hace COMMIT: decide quien lo llama
CREATE OR REPLACE PROCEDURE sp_actualizar_stock_producto (
  p_id_producto NUMBER, p_cantidad_ajuste NUMBER) IS
  v_stock producto.stock_actual%TYPE;
BEGIN
  SELECT stock_actual INTO v_stock FROM producto WHERE id_producto = p_id_producto FOR UPDATE;
  IF v_stock + p_cantidad_ajuste < 0 THEN
    RAISE_APPLICATION_ERROR(-20001, 'Stock insuficiente');
  END IF;
  UPDATE producto SET stock_actual = v_stock + p_cantidad_ajuste WHERE id_producto = p_id_producto;
EXCEPTION
  WHEN NO_DATA_FOUND THEN RAISE_APPLICATION_ERROR(-20002, 'El producto no existe');
END;
/
-- Proceso masivo: repone todos los críticos de una categoría
CREATE OR REPLACE PROCEDURE sp_reponer_criticos_categoria (
  p_id_categoria NUMBER, p_cantidad_reposicion NUMBER) IS
BEGIN
  IF p_cantidad_reposicion IS NULL OR p_cantidad_reposicion <= 0 THEN
    RAISE_APPLICATION_ERROR(-20003, 'La cantidad debe ser mayor que cero');
  END IF;
  FOR r IN (SELECT id_producto, sku FROM producto
            WHERE id_categoria = p_id_categoria AND stock_actual < stock_minimo) LOOP
    sp_actualizar_stock_producto(r.id_producto, p_cantidad_reposicion);
    DBMS_OUTPUT.PUT_LINE('Repuesto ' || r.sku || ' +' || p_cantidad_reposicion);
  END LOOP;
END;
/
CREATE OR REPLACE PROCEDURE sp_generar_reporte_critico IS
BEGIN
  FOR r IN (SELECT sku, nombre, stock_actual, stock_minimo FROM producto
            WHERE stock_actual < stock_minimo ORDER BY sku) LOOP
    DBMS_OUTPUT.PUT_LINE(r.sku || ' ' || r.nombre || ': ' || r.stock_actual || '/' || r.stock_minimo);
  END LOOP;
END;
/
CREATE OR REPLACE FUNCTION fn_calcular_total_pedido (p_id_pedido NUMBER) RETURN NUMBER IS
  v_neto NUMBER;
BEGIN
  SELECT SUM(subtotal) INTO v_neto FROM detalle_pedido WHERE id_pedido = p_id_pedido;
  RETURN v_neto + ROUND(v_neto * 0.19);
END;
/
CREATE OR REPLACE FUNCTION fn_valorizacion_inventario RETURN NUMBER IS
  v_total NUMBER;
BEGIN
  SELECT NVL(SUM(precio_unitario * stock_actual), 0) INTO v_total FROM producto WHERE stock_actual > 0;
  RETURN v_total;
END;
/
