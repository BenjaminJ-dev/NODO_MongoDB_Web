CREATE OR REPLACE PACKAGE pkg_gestion_nodo IS
  TYPE t_rec_cliente IS RECORD (id_cliente cliente.id_cliente%TYPE, nombre cliente.nombre%TYPE);
  TYPE t_varray_skus IS VARRAY(50) OF producto.sku%TYPE;
  e_stock_insuficiente EXCEPTION;
  PRAGMA EXCEPTION_INIT(e_stock_insuficiente, -20001);
  FUNCTION fn_buscar_cliente_rut (p_rut VARCHAR2) RETURN t_rec_cliente;
  FUNCTION fn_skus_criticos RETURN t_varray_skus;
  PROCEDURE sp_reporte_criticos;
  PROCEDURE sp_procesar_venta (p_id_cliente NUMBER, p_id_producto NUMBER, p_cantidad NUMBER,
    o_id_pedido OUT NUMBER, o_total_pedido OUT NUMBER);
END pkg_gestion_nodo;
/
CREATE OR REPLACE PACKAGE BODY pkg_gestion_nodo IS
  FUNCTION fn_calcular_iva_priv (p_neto NUMBER) RETURN NUMBER IS
  BEGIN
    RETURN ROUND(p_neto * 0.19);
  END;

  -- Bloquea la fila hasta el COMMIT o ROLLBACK
  FUNCTION fn_validar_stock_priv (p_id_producto NUMBER, p_cantidad NUMBER) RETURN BOOLEAN IS
    v_stock producto.stock_actual%TYPE;
  BEGIN
    SELECT stock_actual INTO v_stock FROM producto WHERE id_producto = p_id_producto FOR UPDATE;
    RETURN v_stock >= p_cantidad;
  END;

  FUNCTION fn_buscar_cliente_rut (p_rut VARCHAR2) RETURN t_rec_cliente IS
    v_clien t_rec_cliente;
  BEGIN
    SELECT id_cliente, nombre INTO v_clien FROM cliente WHERE rut = p_rut;
    RETURN v_clien;
  EXCEPTION
    WHEN NO_DATA_FOUND THEN RAISE_APPLICATION_ERROR(-20002, 'El cliente no existe');
  END;

  FUNCTION fn_skus_criticos RETURN t_varray_skus IS
    v_skus t_varray_skus;
  BEGIN
    SELECT sku BULK COLLECT INTO v_skus FROM producto
    WHERE stock_actual < stock_minimo AND ROWNUM <= 50;
    RETURN v_skus;
  END;

  PROCEDURE sp_reporte_criticos IS
    v_skus t_varray_skus := fn_skus_criticos;
    v_nombre producto.nombre%TYPE;
    v_faltan NUMBER;
  BEGIN
    FOR i IN 1 .. v_skus.COUNT LOOP
      SELECT nombre, stock_minimo - stock_actual INTO v_nombre, v_faltan
      FROM producto WHERE sku = v_skus(i);
      DBMS_OUTPUT.PUT_LINE(v_skus(i) || ' ' || v_nombre || ': faltan ' || v_faltan);
    END LOOP;
  END;

  PROCEDURE sp_procesar_venta (p_id_cliente NUMBER, p_id_producto NUMBER, p_cantidad NUMBER,
    o_id_pedido OUT NUMBER, o_total_pedido OUT NUMBER) IS
    v_clien NUMBER;
    v_precio producto.precio_unitario%TYPE;
    v_neto NUMBER;
    v_iva NUMBER;
  BEGIN
    IF p_cantidad IS NULL OR p_cantidad <= 0 THEN
      RAISE_APPLICATION_ERROR(-20003, 'La cantidad debe ser mayor que cero');
    END IF;
    SELECT id_cliente INTO v_clien FROM cliente WHERE id_cliente = p_id_cliente;
    IF NOT fn_validar_stock_priv(p_id_producto, p_cantidad) THEN
      RAISE_APPLICATION_ERROR(-20001, 'Stock insuficiente');
    END IF;
    SELECT precio_unitario INTO v_precio FROM producto WHERE id_producto = p_id_producto;
    v_neto := v_precio * p_cantidad;
    v_iva := fn_calcular_iva_priv(v_neto);
    o_total_pedido := v_neto + v_iva;
    INSERT INTO pedido (total_neto, iva, total_pedido, id_cliente)
    VALUES (v_neto, v_iva, o_total_pedido, v_clien)
    RETURNING id_pedido INTO o_id_pedido;
    INSERT INTO detalle_pedido (id_pedido, id_producto, cantidad, precio_unitario, subtotal)
    VALUES (o_id_pedido, p_id_producto, p_cantidad, v_precio, v_neto);
    sp_actualizar_stock_producto(p_id_producto, -p_cantidad);
    COMMIT;
  EXCEPTION
    WHEN NO_DATA_FOUND THEN
      ROLLBACK;
      RAISE_APPLICATION_ERROR(-20002, 'El cliente o producto no existe');
    WHEN OTHERS THEN
      ROLLBACK;
      RAISE;
  END;
END pkg_gestion_nodo;
/
