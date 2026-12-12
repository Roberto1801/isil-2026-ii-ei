<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!doctype html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Supervisión de pedidos - ISIL</title>
    <c:url var="cssUrl" value="/assets/css/app.css"/>
    <link rel="stylesheet" href="${cssUrl}">
</head>
<body>
<div class="contenedor">
    <header class="cabecera">
        <div><h1>Supervisión de pedidos</h1><p class="subtitulo">Consulte el estado de los pedidos y sus revisiones.</p></div>
        <nav class="acciones-cabecera" aria-label="Navegación">
            <c:url var="pedidosUrl" value="/pedidos"/>
            <c:url var="reportesUrl" value="/reportes/pedidos"/>
            <a href="${pedidosUrl}" class="boton-link boton-link-secundario">Pedidos</a>
            <a href="${reportesUrl}" class="boton-link boton-link-secundario">Reportes</a>
            <c:url var="logoutUrl" value="/logout"/>
            <form method="post" action="${logoutUrl}">
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
                <button type="submit">Cerrar sesión</button>
            </form>
        </nav>
    </header>
    <section class="tarjeta">
        <c:if test="${not empty exito}"><p class="alerta exito" role="status"><c:out value="${exito}"/></p></c:if>
        <c:if test="${not empty error}"><p class="alerta error" role="alert"><c:out value="${error}"/></p></c:if>
        <c:if test="${not empty resumen}">
            <h2>Resumen general</h2>
            <p>Total: <c:out value="${resumen.totalPedidos}"/> · Revisados: <c:out value="${resumen.totalRevisados}"/>
                · Pendientes: <c:out value="${resumen.totalPendientes}"/>
                · Revisado: <fmt:formatNumber value="${resumen.porcentajeRevisado}" maxFractionDigits="2"/>%</p>
        </c:if>
        <c:url var="supervisionUrl" value="/supervision/pedidos"/>
        <form method="get" action="${supervisionUrl}">
            <label>Estado
                <select name="estado">
                    <option value="" ${empty estado ? 'selected' : ''}>Todos</option>
                    <option value="PENDIENTE" ${estado eq 'PENDIENTE' ? 'selected' : ''}>Pendientes</option>
                    <option value="REVISADO" ${estado eq 'REVISADO' ? 'selected' : ''}>Revisados</option>
                </select>
            </label>
            <button type="submit">Consultar</button>
        </form>
    </section>
    <section class="tarjeta">
        <h2>Pedidos</h2>
        <div class="tabla-scroll">
            <table>
                <thead><tr><th>ID</th><th>Cliente</th><th>Producto</th><th>Total</th><th>Estado</th>
                    <th>Observación</th><th>Fecha de revisión</th><th>Acciones</th></tr></thead>
                <tbody>
                <c:forEach var="pedido" items="${pedidos}">
                    <tr>
                        <td><c:out value="${pedido.pedidoId}"/></td>
                        <td><c:out value="${pedido.cliente}"/></td>
                        <td><c:out value="${pedido.productoCodigo}"/></td>
                        <td>S/ <fmt:formatNumber value="${pedido.total}" minFractionDigits="2" maxFractionDigits="2"/></td>
                        <td><c:out value="${pedido.revisado ? 'Revisado' : 'Pendiente'}"/></td>
                        <td><c:out value="${pedido.observacion}" default="—"/></td>
                        <td><c:out value="${pedido.fechaRevision}" default="—"/></td>
                        <td>
                            <c:if test="${puedeRevisar and not pedido.revisado}">
                                <c:url var="revisarUrl" value="/supervision/pedidos/${pedido.pedidoId}/revisar"/>
                                <form method="post" action="${revisarUrl}">
                                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
                                    <label>Observación para pedido #<c:out value="${pedido.pedidoId}"/>
                                        <textarea name="observacion" required maxlength="500" rows="2"></textarea>
                                    </label>
                                    <button type="submit">Revisar pedido</button>
                                </form>
                            </c:if>
                        </td>
                    </tr>
                </c:forEach>
                <c:if test="${empty pedidos and empty error}"><tr><td colspan="8" class="sin-datos">No hay pedidos para este filtro.</td></tr></c:if>
                </tbody>
            </table>
        </div>
    </section>
</div>
</body>
</html>
