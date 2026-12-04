-- V3: 2차 관리 API(공통코드 AD-08, 메뉴 AD-09, 메뉴 권한 AD-10)의 메뉴와 관리자 권한.
-- 화면은 2차에 만들므로 메뉴 트리에는 숨긴다(USE_YN = 'N'). 권한 검사는 ROLE_MENU_PERMISSION 으로 하므로 API 는 쓸 수 있다.
SET NAMES UTF8MB4;

INSERT INTO `MENU` (`MENU_CODE`, `PARENT_ID`, `AREA`, `NAME`, `PATH`, `SORT_ORDER`, `USE_YN`)
SELECT c.code, p.MENU_ID, 'ADMIN', c.name, c.path, c.sort_order, 'N'
FROM (
    SELECT 'AD-08' AS code, '공통코드 관리' AS name, '/admin/codes' AS path, 40 AS sort_order
    UNION ALL SELECT 'AD-09', '메뉴 관리', '/admin/menus', 50
    UNION ALL SELECT 'AD-10', '메뉴 권한 관리', '/admin/permissions', 60
) c
JOIN `MENU` p ON p.MENU_CODE = 'ADG-SYSTEM';

INSERT INTO `ROLE_MENU_PERMISSION` (`ROLE`, `MENU_ID`, `CAN_ACCESS`, `CAN_READ`, `CAN_CREATE`, `CAN_UPDATE`, `CAN_DELETE`)
SELECT 'ADMIN', m.MENU_ID, 1, 1, 1, 1, 1 FROM `MENU` m WHERE m.MENU_CODE IN ('AD-08', 'AD-09', 'AD-10');
