
drop database biblioteca;
create database biblioteca;
use biblioteca;

create table libros (
id_libro int auto_increment primary key,
isbn varchar(20) unique,
titulo varchar(200) not null,
autor varchar(150) not null,
editorial varchar(100),
anio_publicacion int,
categoria varchar(80)
);

create table ejemplares (
id_ejemplar int auto_increment primary key,
id_libro int not null,
codigo_barras varchar(60) not null unique,
ubicacion varchar(80),
estado enum('disponible', 'prestado', 'reparacion', 'perdido', 'baja') not null default 'disponible',
fecha_registro datetime not null default current_timestamp,
constraint fk_ejemplares_libros foreign key (id_libro) references libros (id_libro)
);

create table usuarios (
id_usuario int auto_increment primary key,
nombre_completo varchar(150) not null,
nombre_usuario varchar(60) not null unique,
contrasena_hash varchar(255) not null,
rol enum('lector', 'bibliotecario', 'administrador') not null default 'lector',
estado enum('activo', 'suspendido', 'inactivo') not null default 'activo',
correo varchar(150) unique,
telefono varchar(25),
limite_prestamos int not null default 3,
fecha_alta datetime not null default current_timestamp
);

create table prestamos (
id_prestamo int auto_increment primary key,
id_ejemplar int not null,
id_usuario int not null,
fecha_prestamo datetime not null default current_timestamp,
fecha_vencimiento datetime not null,
fecha_devolucion datetime null,
estado enum('activo', 'devuelto', 'retrasado') not null default 'activo',
constraint fk_prestamos_ejemplares foreign key (id_ejemplar) references ejemplares (id_ejemplar),
constraint fk_prestamos_usuarios foreign key (id_usuario) references usuarios (id_usuario),
constraint chk_fechas_prestamo check (fecha_vencimiento >= fecha_prestamo)
);


create table auditoria (
id_auditoria int auto_increment primary key,
tabla_afectada varchar(60) not null,
operacion enum('insert', 'update', 'delete') not null,
fecha_hora datetime not null default current_timestamp,
usuario_responsable varchar(120) not null,
informacion_anterior text null,
informacion_nueva text null
);

delimiter //
create procedure sp_registrar_prestamo(
in p_codigo_barras varchar(50),
in p_nombre_usuario varchar(60),
in p_dias_prestamo int,
out p_id_prestamo int,
out p_fecha_vencimiento datetime,
out p_mensaje varchar(200)
)
begin
declare v_id_ejemplar int;
declare v_estado_ejemplar varchar(20);
declare v_id_usuario int;
declare v_estado_usuario varchar(20);
declare v_limite_prestamos int;
declare v_abiertos int;
declare v_valido tinyint default 1;
declare exit handler for sqlexception
begin
rollback;
set p_id_prestamo = null;
set p_fecha_vencimiento = null;
set p_mensaje = 'error al registrar el prestamo';
end;

start transaction;

select id_ejemplar, estado
into v_id_ejemplar, v_estado_ejemplar
from ejemplares
where codigo_barras = p_codigo_barras
for update;

if v_id_ejemplar is null then
set p_mensaje = 'ejemplar no encontrado';
set v_valido = 0;
elseif v_estado_ejemplar <> 'disponible' then
set p_mensaje = 'el ejemplar no esta disponible';
set v_valido = 0;
end if;

if v_valido = 1 then
select id_usuario, estado, limite_prestamos
into v_id_usuario, v_estado_usuario, v_limite_prestamos
from usuarios
where nombre_usuario = p_nombre_usuario;

if v_id_usuario is null then
set p_mensaje = 'usuario no encontrado';
set v_valido = 0;
elseif v_estado_usuario <> 'activo' then
set p_mensaje = 'el usuario no esta activo';
set v_valido = 0;
end if;
end if;

if v_valido = 1 then
select count(*)
into v_abiertos
from prestamos
where id_usuario = v_id_usuario
and fecha_devolucion is null;

if v_abiertos >= v_limite_prestamos then
set p_mensaje = 'limite de prestamos alcanzado';
set v_valido = 0;
end if;
end if;

if v_valido = 1 then
set p_fecha_vencimiento = date_add(current_timestamp, interval p_dias_prestamo day);

insert into prestamos (id_ejemplar, id_usuario, fecha_prestamo, fecha_vencimiento, fecha_devolucion, estado)
values (v_id_ejemplar, v_id_usuario, current_timestamp, p_fecha_vencimiento, null, 'activo');

set p_id_prestamo = last_insert_id();

update ejemplares
set estado = 'prestado'
where id_ejemplar = v_id_ejemplar;

set p_mensaje = 'prestamo registrado correctamente';
commit;
else
set p_id_prestamo = null;
set p_fecha_vencimiento = null;
rollback;
end if;
end //

create procedure sp_registrar_devolucion(
in p_codigo_barras varchar(50),
out p_dias_retraso int,
out p_mensaje varchar(200)
)
begin
declare v_id_ejemplar int;
declare v_id_prestamo int;
declare v_fecha_vencimiento datetime;
declare v_ahora datetime;
declare exit handler for sqlexception
begin
rollback;
set p_dias_retraso = 0;
set p_mensaje = 'error al registrar la devolucion';
end;

start transaction;

select id_ejemplar
into v_id_ejemplar
from ejemplares
where codigo_barras = p_codigo_barras
for update;

if v_id_ejemplar is null then
set p_dias_retraso = 0;
set p_mensaje = 'ejemplar no encontrado';
rollback;
else
select id_prestamo, fecha_vencimiento
into v_id_prestamo, v_fecha_vencimiento
from prestamos
where id_ejemplar = v_id_ejemplar
and fecha_devolucion is null
order by id_prestamo desc
limit 1
for update;

if v_id_prestamo is null then
set p_dias_retraso = 0;
set p_mensaje = 'no existe prestamo abierto para este ejemplar';
rollback;
else
set v_ahora = current_timestamp;
set p_dias_retraso = greatest(0, timestampdiff(day, v_fecha_vencimiento, v_ahora));

update prestamos
set fecha_devolucion = v_ahora,
estado = 'devuelto'
where id_prestamo = v_id_prestamo;

update ejemplares
set estado = 'disponible'
where id_ejemplar = v_id_ejemplar;

set p_mensaje = 'devolucion registrada correctamente';
commit;
end if;
end if;
end //
-- recibe los nombres y da los datos de prestamos
create procedure sp_resumen_usuario(
in p_nombre_usuario varchar(60),
out p_prestamos_activos int,
out p_prestamos_retrasados int,
out p_limite_prestamos int
)
begin
declare v_id_usuario int;

select id_usuario, limite_prestamos
into v_id_usuario, p_limite_prestamos
from usuarios
where nombre_usuario = p_nombre_usuario;

if v_id_usuario is null then
set p_prestamos_activos = 0;
set p_prestamos_retrasados = 0;
set p_limite_prestamos = 0;
else
select count(*)
into p_prestamos_activos
from prestamos
where id_usuario = v_id_usuario
and fecha_devolucion is null;

select count(*)
into p_prestamos_retrasados
from prestamos
where id_usuario = v_id_usuario
and fecha_devolucion is null
and fecha_vencimiento < current_timestamp;
end if;
end //

delimiter ;
-- aqui estan las funciones almacenadas
delimiter //

create function fn_ejemplares_disponibles(p_id_libro int)
returns int
reads sql data
begin
declare v_total int default 0;
select count(*)
into v_total
from ejemplares
where id_libro = p_id_libro
and estado = 'disponible';
return v_total;
end //

create function fn_dias_retraso(p_id_prestamo int)
returns int
reads sql data
begin
declare v_fecha_vencimiento datetime;
declare v_fecha_referencia datetime;
declare v_dias int default 0;

select fecha_vencimiento, coalesce(fecha_devolucion, current_timestamp)
into v_fecha_vencimiento, v_fecha_referencia
from prestamos
where id_prestamo = p_id_prestamo;

if v_fecha_vencimiento is not null and v_fecha_referencia > v_fecha_vencimiento then
set v_dias = timestampdiff(day, v_fecha_vencimiento, v_fecha_referencia);
end if;

return v_dias;
end //

delimiter ;

-- Los triggers de validacion

delimiter //

create trigger trg_prestamos_before_insert
before insert on prestamos
for each row
begin
declare v_estado_ejemplar varchar(20);
declare v_estado_usuario varchar(20);
declare v_limite_prestamos int;
declare v_prestamos_abiertos int;

if new.fecha_vencimiento < new.fecha_prestamo then
signal sqlstate '45000'
set message_text = 'la fecha de vencimiento no puede ser anterior a la fecha de prestamo';
end if;

select estado into v_estado_ejemplar
from ejemplares
where id_ejemplar = new.id_ejemplar;

if v_estado_ejemplar is null or v_estado_ejemplar <> 'disponible' then
signal sqlstate '45000'
set message_text = 'el ejemplar no existe o no esta disponible para prestamo';
end if;

select estado, limite_prestamos
into v_estado_usuario, v_limite_prestamos
from usuarios
where id_usuario = new.id_usuario;

if v_estado_usuario is null or v_estado_usuario <> 'activo' then
signal sqlstate '45000'
set message_text = 'el usuario no existe o su cuenta no esta activa';
end if;

select count(*)
into v_prestamos_abiertos
from prestamos p
join ejemplares e on p.id_ejemplar = e.id_ejemplar
where p.id_usuario = new.id_usuario
and p.fecha_devolucion is null;

if v_prestamos_abiertos >= v_limite_prestamos then
signal sqlstate '45000'
set message_text = 'el usuario ha alcanzado su limite maximo de prestamos abiertos';
end if;
end //



create trigger trg_ejemplares_before_update
before update on ejemplares
for each row
begin
declare v_abiertos int;

select count(*)
into v_abiertos
from prestamos
where id_ejemplar = new.id_ejemplar
and fecha_devolucion is null;

if new.estado = 'disponible' and v_abiertos > 0 then
signal sqlstate '45000'
set message_text = 'no se puede marcar como disponible un ejemplar con prestamo abierto';
end if;

if new.estado = 'prestado' and v_abiertos = 0 then
signal sqlstate '45000'
set message_text = 'no se puede marcar como prestado un ejemplar sin prestamo abierto';
end if;
end //

delimiter ;

-- aqui estan los triggers
delimiter //

create trigger trg_ejemplares_after_update
after update on ejemplares
for each row
begin
declare v_usuario varchar(120);
set v_usuario = coalesce(@app_usuario, current_user());

if not (old.ubicacion <=> new.ubicacion) or not (old.estado <=> new.estado) then
insert into auditoria (tabla_afectada, operacion, usuario_responsable, informacion_anterior, informacion_nueva)
values (
'ejemplares',
'update',
v_usuario,
concat('id_ejemplar=', old.id_ejemplar, '; codigo_barras=', old.codigo_barras, '; ubicacion=', coalesce(old.ubicacion, 'null'), '; estado=', old.estado),
concat('id_ejemplar=', new.id_ejemplar, '; codigo_barras=', new.codigo_barras, '; ubicacion=', coalesce(new.ubicacion, 'null'), '; estado=', new.estado)
);
end if;
end //

create trigger trg_prestamos_after_insert
after insert on prestamos
for each row
begin
declare v_usuario varchar(120);
set v_usuario = coalesce(@app_usuario, current_user());

insert into auditoria (tabla_afectada, operacion, usuario_responsable, informacion_anterior, informacion_nueva)
values (
'prestamos',
'insert',
v_usuario,
null,
concat('id_prestamo=', new.id_prestamo, '; id_ejemplar=', new.id_ejemplar, '; id_usuario=', new.id_usuario, '; fecha_vencimiento=', new.fecha_vencimiento, '; estado=', new.estado)
);
end //

delimiter ;
-- estos son de prueba
insert into libros (isbn, titulo, autor, editorial, anio_publicacion, categoria) values
('9780134685991', 'effective java', 'joshua bloch', 'addison-wesley', 2018, 'programacion'),
('9780201633610', 'design patterns', 'erich gamma', 'addison-wesley', 1994, 'arquitectura de software'),
('9780132350884', 'clean code', 'robert c martin', 'prentice hall', 2008, 'ingenieria de software'),
('9780262033848', 'introduction to algorithms', 'thomas h cormen', 'mit press', 2009, 'algoritmos');

insert into ejemplares (id_libro, codigo_barras, ubicacion, estado) values
(1, 'cb-1001', 'estante-a1', 'disponible'),
(1, 'cb-1002', 'estante-a1', 'prestado'),
(2, 'cb-2001', 'estante-b2', 'disponible'),
(2, 'cb-2002', 'estante-b2', 'reparacion'),
(3, 'cb-3001', 'estante-c1', 'prestado'),
(4, 'cb-4001', 'estante-d3', 'disponible');

insert into usuarios (nombre_completo, nombre_usuario, contrasena_hash, rol, estado, correo, telefono, limite_prestamos) values
('carlos daniel ayala nieto', 'cayala', sha2('contr1', 256), 'lector', 'activo', 'carlos.ayala@ejemplo.com', '4451000001', 3),
('ana maria lopez ruiz', 'alopez', sha2('contr2', 256), 'lector', 'activo', 'ana.lopez@ejemplo.com', '4451000002', 2),
('luis fernando torres', 'ltorres', sha2('contr3', 256), 'lector', 'activo', 'luis.torres@ejemplo.com', '4451000003', 3),
('sofia mendoza cruz', 'smendoza', sha2('contr4', 256), 'bibliotecario', 'activo', 'sofia.mendoza@ejemplo.com', '4451000004', 5);

insert into usuarios (nombre_completo, nombre_usuario, contrasena_hash, rol, estado, correo, telefono, limite_prestamos) values
('jason sql gonzalez', 'jsqlgonzalez', sha2('contr5', 256), 'administrador', 'activo', 'jason.gonzalez@ejemplo.com', '4451000005', 10);


create role if not exists 'rol_lector';
create role if not exists 'rol_bibliotecario';
create role if not exists 'rol_administrador';

grant select on biblioteca.libros to 'rol_lector';
grant select on biblioteca.ejemplares to 'rol_lector';
grant select on biblioteca.prestamos to 'rol_lector';
grant execute on function biblioteca.fn_ejemplares_disponibles to 'rol_lector';
grant execute on function biblioteca.fn_dias_retraso to 'rol_lector';

grant select, insert, update on biblioteca.libros to 'rol_bibliotecario';
grant select, insert, update on biblioteca.ejemplares to 'rol_bibliotecario';
grant select, insert, update on biblioteca.prestamos to 'rol_bibliotecario';
grant select on biblioteca.usuarios to 'rol_bibliotecario';
grant select on biblioteca.auditoria to 'rol_bibliotecario';
grant execute on function biblioteca.fn_ejemplares_disponibles to 'rol_bibliotecario';
grant execute on function biblioteca.fn_dias_retraso to 'rol_bibliotecario';

grant all privileges on biblioteca.* to 'rol_administrador';

create user if not exists 'cayala'@'localhost' identified by 'contr1';
create user if not exists 'alopez'@'localhost' identified by 'contr2';
create user if not exists 'ltorres'@'localhost' identified by 'contr3';
create user if not exists 'smendoza'@'localhost' identified by 'contr4';

grant 'rol_lector' to 'cayala'@'localhost';
grant 'rol_lector' to 'alopez'@'localhost';
grant 'rol_lector' to 'ltorres'@'localhost';
grant 'rol_bibliotecario' to 'smendoza'@'localhost';

set default role 'rol_lector' to 'cayala'@'localhost';
set default role 'rol_lector' to 'alopez'@'localhost';
set default role 'rol_lector' to 'ltorres'@'localhost';
set default role 'rol_bibliotecario' to 'smendoza'@'localhost';

create user if not exists 'jsqlgonzalez'@'localhost' identified by 'contr5';
grant 'rol_administrador' to 'jsqlgonzalez'@'localhost';
set default role 'rol_administrador' to 'jsqlgonzalez'@'localhost';

flush privileges;
select *from usuarios;

-- usuario extra


CREATE USER IF NOT EXISTS 'biblioteca_app'@'localhost'
IDENTIFIED BY 'biblioteca123';

ALTER USER 'biblioteca_app'@'localhost'
IDENTIFIED BY 'biblioteca123';

GRANT SELECT ON biblioteca.usuarios
TO 'biblioteca_app'@'localhost';

GRANT SELECT, INSERT, UPDATE, DELETE
ON biblioteca.libros
TO 'biblioteca_app'@'localhost';

GRANT SELECT, INSERT, UPDATE, DELETE
ON biblioteca.ejemplares
TO 'biblioteca_app'@'localhost';

GRANT SELECT ON biblioteca.prestamos
TO 'biblioteca_app'@'localhost';

GRANT SELECT ON biblioteca.auditoria
TO 'biblioteca_app'@'localhost';

GRANT EXECUTE ON biblioteca.*
TO 'biblioteca_app'@'localhost';

FLUSH PRIVILEGES;