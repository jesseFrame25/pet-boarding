CREATE TABLE IF NOT EXISTS pet_member (
  id VARCHAR(40) PRIMARY KEY, name VARCHAR(60) NOT NULL, phone VARCHAR(24) NOT NULL UNIQUE,
  backup_contact VARCHAR(100) NOT NULL DEFAULT '', note VARCHAR(500) NOT NULL DEFAULT '',
  active BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS pet_profile (
  id VARCHAR(40) PRIMARY KEY, member_id VARCHAR(40) NOT NULL, name VARCHAR(60) NOT NULL,
  category VARCHAR(15) NOT NULL, breed VARCHAR(60) NOT NULL DEFAULT '', sex VARCHAR(10) NOT NULL DEFAULT '',
  birth_date DATE NULL, weight DECIMAL(6,2) NULL, photo VARCHAR(240) NOT NULL DEFAULT '',
  feeding VARCHAR(250) NOT NULL DEFAULT '', allergies VARCHAR(250) NOT NULL DEFAULT '',
  temperament VARCHAR(250) NOT NULL DEFAULT '', instructions VARCHAR(500) NOT NULL DEFAULT '',
  FOREIGN KEY (member_id) REFERENCES pet_member(id)
);
CREATE TABLE IF NOT EXISTS pet_cage (
  id VARCHAR(40) PRIMARY KEY, code VARCHAR(30) NOT NULL UNIQUE, zone VARCHAR(60) NOT NULL,
  category VARCHAR(15) NOT NULL, size_label VARCHAR(40) NOT NULL DEFAULT '',
  nightly_rate DECIMAL(10,2) NOT NULL, state VARCHAR(15) NOT NULL DEFAULT 'READY'
);
CREATE TABLE IF NOT EXISTS pet_stay (
  id VARCHAR(40) PRIMARY KEY, pet_id VARCHAR(40) NOT NULL, cage_id VARCHAR(40) NOT NULL,
  start_date DATE NOT NULL, end_date DATE NOT NULL, nightly_rate DECIMAL(10,2) NOT NULL,
  status VARCHAR(15) NOT NULL, belongings VARCHAR(250) NOT NULL DEFAULT '',
  instructions VARCHAR(500) NOT NULL DEFAULT '', pickup_contact VARCHAR(100) NOT NULL DEFAULT '',
  handoff VARCHAR(500) NOT NULL DEFAULT '', checked_in_at DATETIME NULL, checked_out_at DATETIME NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, created_by VARCHAR(64) NOT NULL,
  FOREIGN KEY (pet_id) REFERENCES pet_profile(id), FOREIGN KEY (cage_id) REFERENCES pet_cage(id),
  INDEX (cage_id, status, start_date, end_date), INDEX (pet_id, status, start_date)
);
CREATE TABLE IF NOT EXISTS pet_cage_move (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, stay_id VARCHAR(40) NOT NULL, old_cage VARCHAR(40) NOT NULL,
  new_cage VARCHAR(40) NOT NULL, operator VARCHAR(64) NOT NULL, moved_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (stay_id) REFERENCES pet_stay(id)
);
CREATE TABLE IF NOT EXISTS pet_catalog (
  id VARCHAR(40) PRIMARY KEY, name VARCHAR(60) NOT NULL UNIQUE, category VARCHAR(15) NOT NULL,
  price DECIMAL(10,2) NOT NULL, minutes INT NOT NULL, active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE IF NOT EXISTS pet_service_order (
  id VARCHAR(40) PRIMARY KEY, pet_id VARCHAR(40) NOT NULL, stay_id VARCHAR(40) NULL, catalog_id VARCHAR(40) NOT NULL,
  name VARCHAR(60) NOT NULL, price DECIMAL(10,2) NOT NULL, status VARCHAR(15) NOT NULL,
  assignee BIGINT NULL, note VARCHAR(500) NOT NULL DEFAULT '', photo VARCHAR(240) NOT NULL DEFAULT '',
  created_by VARCHAR(64) NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  completed_at DATETIME NULL, FOREIGN KEY (pet_id) REFERENCES pet_profile(id),
  FOREIGN KEY (stay_id) REFERENCES pet_stay(id), FOREIGN KEY (catalog_id) REFERENCES pet_catalog(id),
  INDEX (stay_id, status), INDEX (assignee, status)
);
CREATE TABLE IF NOT EXISTS pet_care_task (
  id VARCHAR(40) PRIMARY KEY, stay_id VARCHAR(40) NOT NULL, due_at DATETIME NOT NULL,
  name VARCHAR(60) NOT NULL, status VARCHAR(15) NOT NULL DEFAULT 'PENDING', assignee BIGINT NULL,
  operator VARCHAR(64) NULL, completed_at DATETIME NULL, note VARCHAR(500) NOT NULL DEFAULT '',
  photo VARCHAR(240) NOT NULL DEFAULT '', UNIQUE (stay_id, due_at, name),
  FOREIGN KEY (stay_id) REFERENCES pet_stay(id)
);
CREATE TABLE IF NOT EXISTS pet_incident (
  id VARCHAR(40) PRIMARY KEY, stay_id VARCHAR(40) NOT NULL, task_id VARCHAR(40) NULL,
  description VARCHAR(500) NOT NULL, happened_at DATETIME NOT NULL, status VARCHAR(15) NOT NULL,
  owner_contact VARCHAR(250) NOT NULL DEFAULT '', handling VARCHAR(500) NOT NULL DEFAULT '',
  photo VARCHAR(240) NOT NULL DEFAULT '', assignee BIGINT NULL, created_by VARCHAR(64) NOT NULL,
  FOREIGN KEY (stay_id) REFERENCES pet_stay(id), FOREIGN KEY (task_id) REFERENCES pet_care_task(id)
);
CREATE TABLE IF NOT EXISTS pet_billing_terms (
  reference_id VARCHAR(40) PRIMARY KEY, discount DECIMAL(10,2) NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS pet_receipt (
  id VARCHAR(40) PRIMARY KEY, reference_id VARCHAR(40) NOT NULL UNIQUE,
  boarding_amount DECIMAL(10,2) NOT NULL, services_amount DECIMAL(10,2) NOT NULL,
  discount DECIMAL(10,2) NOT NULL DEFAULT 0, total DECIMAL(10,2) NOT NULL,
  operator VARCHAR(64) NOT NULL, closed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS pet_ledger (
  id VARCHAR(40) PRIMARY KEY, reference_id VARCHAR(40) NOT NULL,
  kind VARCHAR(15) NOT NULL, amount DECIMAL(10,2) NOT NULL, method VARCHAR(15) NOT NULL,
  note VARCHAR(250) NOT NULL DEFAULT '', operator VARCHAR(64) NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX (reference_id, created_at)
);

INSERT IGNORE INTO pet_cage (id,code,zone,category,size_label,nightly_rate) VALUES
('C-A01','A01','猫咪区','CAT','标准套间',98),('C-A02','A02','猫咪区','CAT','标准套间',98),
('C-B01','B01','犬舍区','DOG','宽敞套间',138),('C-B02','B02','犬舍区','DOG','标准套间',118),
('C-C01','C01','小宠区','SMALL','小宠独立间',68),('C-D01','D01','独立房间','ALL','通用独立间',158);
INSERT IGNORE INTO pet_catalog VALUES
('ITEM-BATH','洗澡','ALL',68,40,TRUE),('ITEM-TRIM','修毛','ALL',88,45,TRUE),
('ITEM-STYLE','美容','ALL',128,60,TRUE),('ITEM-NAILS','指甲修剪','ALL',28,15,TRUE);

INSERT IGNORE INTO sys_menu
(menu_id,menu_name,parent_id,order_num,path,component,is_frame,is_cache,menu_type,visible,status,perms,icon,create_by,create_time)
VALUES
(7100,'宠物寄养',0,0,'pet',NULL,1,0,'M','0','0','','star','admin',NOW()),
(7101,'门店工作台',7100,1,'dashboard','pet/dashboard/index',1,0,'C','0','0','pet:desk','dashboard','admin',NOW()),
(7102,'会员与宠物',7100,2,'profiles','pet/profiles/index',1,0,'C','0','0','pet:desk','people','admin',NOW()),
(7103,'笼位与寄养',7100,3,'boarding','pet/boarding/index',1,0,'C','0','0','pet:desk','list','admin',NOW()),
(7104,'洗护服务',7100,4,'services','pet/services/index',1,0,'C','0','0','pet:work','shopping','admin',NOW()),
(7105,'照护与异常',7100,5,'care','pet/care/index',1,0,'C','0','0','pet:work','edit','admin',NOW()),
(7106,'结算台',7100,6,'billing','pet/billing/index',1,0,'C','0','0','pet:desk','money','admin',NOW()),
(7107,'目录维护',7100,7,'settings','pet/settings/index',1,0,'C','0','0','pet:manage','dict','admin',NOW());
INSERT IGNORE INTO sys_role
(role_id,role_name,role_key,role_sort,data_scope,menu_check_strictly,dept_check_strictly,status,del_flag,create_by,create_time,remark)
VALUES (81,'寄养前台','pet_desk',3,1,1,1,'0','0','admin',NOW(),'办理前台业务'),
(82,'照护与美容','pet_care',4,1,1,1,'0','0','admin',NOW(),'处理分派的任务');
INSERT IGNORE INTO sys_role_menu VALUES
(81,7100),(81,7101),(81,7102),(81,7103),(81,7104),(81,7105),(81,7106),
(82,7100),(82,7104),(82,7105);
