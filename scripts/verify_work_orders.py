"""Opt-in local HTTP/MySQL acceptance test with isolated, automatically removed fixtures.
Requires requests, Pillow and playwright, a running Tomcat, seeded MySQL and migration 006.
Never modifies existing bookings. Screenshot data belongs to this test run.
"""
import argparse, concurrent.futures, io, json, os, re, subprocess, time, uuid
from pathlib import Path
import requests
from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright

parser=argparse.ArgumentParser()
parser.add_argument('--base',default='http://localhost:8080/carcare')
parser.add_argument('--mysql',default='C:/xampp/mysql/bin/mysql.exe')
parser.add_argument('--database',default='carcare_db')
parser.add_argument('--output',type=Path,required=True)
args=parser.parse_args(); args.output.mkdir(parents=True,exist_ok=True)
base=args.base.rstrip('/'); marker='WF'+uuid.uuid4().hex[:8]
assert re.fullmatch(r'[A-Za-z0-9_]+',args.database)
records=[]; users=[]; staff=[]; customers=[]; vehicles=[]; bookings=[]; photo_names=[]
def sql(query):
    result=subprocess.run([args.mysql,'-h',os.getenv('DB_HOST','127.0.0.1'),'-P',os.getenv('DB_PORT','3306'),'-u',os.getenv('DB_USER','root'),'--default-character-set=utf8mb4','--batch','--raw','--skip-column-names',args.database],input=query.encode('utf-8'),capture_output=True,check=True)
    return result.stdout.decode('utf-8').strip()
def scalar(query): return int(sql(query))
def insert(query): return scalar(query+'; SELECT LAST_INSERT_ID();')
def check(name,condition,detail=''):
    records.append({'test':name,'result':'PASS' if condition else 'FAIL','detail':detail})
    print(('PASS ' if condition else 'FAIL ')+name,flush=True)
    assert condition, name+' '+detail
passwords={}
for line in Path('README.md').read_text(encoding='utf-8').splitlines():
    if line.startswith('| **') and '| `' in line:
        cells=line.split('|'); passwords[cells[2].strip().strip('`')]=cells[3].strip().strip('`')
def fixture_user(source,suffix):
    name=marker+suffix
    uid=insert(f"INSERT INTO users(username,password_hash,full_name,email,phone,role_id,status) SELECT '{name}',password_hash,'Kiểm thử {suffix}','{name}@example.test','{name}',role_id,'ACTIVE' FROM users WHERE username='{source}'")
    users.append(uid); sql(f'INSERT INTO user_roles(user_id,role_id) SELECT {uid},role_id FROM users WHERE user_id={uid}')
    return uid,name,passwords[source]
def login(name,password):
    s=requests.Session(); r=s.post(base+'/auth?action=login',data={'username':name,'password':password},timeout=30)
    assert '/home' in r.url, 'Login failed: '+name
    return s
def token(s,path='/jobs'):
    r=s.get(base+path,timeout=30); assert r.status_code==200,(r.status_code,r.text[:300])
    m=re.search(r'<meta name="csrf-token" content="([^"]+)"',r.text); assert m,'Missing CSRF token';return m.group(1)
def post(s,path,data,files=None,expected=302):
    payload={'csrfToken':token(s,'/additional-services' if s is customer or s is stranger else '/jobs'),**data}
    r=s.post(base+path,data=payload,files=files,allow_redirects=False,timeout=45)
    assert r.status_code==expected,(path,r.status_code,r.text[-2000:])
    return r
def new_booking(customer_id,vehicle_id,status='CONFIRMED'):
    code=marker+str(len(bookings)+1)
    bid=insert(f"INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES ('{code}',{customer_id},{vehicle_id},NOW(),'{status}')")
    bookings.append(bid)
    sql(f'INSERT INTO booking_services(booking_id,service_id,price) SELECT {bid},service_id,base_price FROM services WHERE status=\'ACTIVE\' ORDER BY service_id LIMIT 2')
    return bid
browser=None; pw=None
try:
    cuid,cname,cpass=fixture_user('customer','owner')
    cid=insert(f"INSERT INTO customers(user_id,full_name,phone,email) VALUES ({cuid},'Khách kiểm thử tiếp nhận','{marker}C','{marker}C@example.test')");customers.append(cid)
    other_uid,oname,opass=fixture_user('customer','other')
    other_cid=insert(f"INSERT INTO customers(user_id,full_name,phone,email) VALUES ({other_uid},'Khách khác','{marker}O','{marker}O@example.test')");customers.append(other_cid)
    vid=insert(f"INSERT INTO vehicles(customer_id,license_plate,brand,model,vehicle_type) VALUES ({cid},'{marker}','Toyota','Camry','SEDAN')");vehicles.append(vid)
    ouid,tname,tpass=fixture_user('technician','tech')
    sid=insert(f"INSERT INTO staff(user_id,position,status) VALUES ({ouid},'Kỹ thuật viên','AVAILABLE')");staff.append(sid)
    xuid,xname,xpass=fixture_user('technician','unassigned')
    xsid=insert(f"INSERT INTO staff(user_id,position,status) VALUES ({xuid},'Kỹ thuật viên','AVAILABLE')");staff.append(xsid)
    reception=login('receptionist',passwords['receptionist']); tech=login(tname,tpass); outsider=login(xname,xpass)
    customer=login(cname,cpass);stranger=login(oname,opass);manager=login('manager',passwords['manager'])
    pw=sync_playwright().start();browser=pw.chromium.launch(executable_path=os.getenv('CHROME_PATH','C:/Program Files/Google/Chrome/Application/chrome.exe'),headless=True)
    context=browser.new_context(viewport={'width':1440,'height':1000},locale='vi-VN')
    page=context.new_page()
    def snapshot(session,path,name,mobile=False):
        context.clear_cookies();context.add_cookies([{'name':c.name,'value':c.value,'url':base} for c in session.cookies])
        page.set_viewport_size({'width':390,'height':844} if mobile else {'width':1440,'height':1000})
        r=page.goto(base+path,wait_until='load',timeout=60000); assert r.status==200,(path,r.status)
        if name.startswith('01-'):
            page.locator('[name=inspectorId]').select_option(str(sid));page.locator('[name=odometer]').fill('42500');page.locator('[name=fuel]').select_option('HALF')
            page.locator('[name=exterior]').fill(data['exterior']);page.locator('[name=belongings]').fill(data['belongings'])
            page.locator('[name=photos]').set_input_files({'name':'car.png','mimeType':'image/png','buffer':png})
        page.screenshot(path=str(args.output/name),full_page=True,animations='disabled')
        check('UI '+name,not page.locator('body').inner_text().startswith('HTTP Status'))
    bid=new_booking(cid,vid)
    pending=new_booking(cid,vid,'PENDING')
    data={'action':'receive','bookingId':bid,'inspectorId':sid,'odometer':42500,'fuel':'HALF','exterior':'Xước nhẹ cản trước bên phải. Kính và đèn nguyên vẹn.','belongings':'Một ô trong cốp xe.'}
    image=Image.new('RGB',(1000,560),'#dce7ed');draw=ImageDraw.Draw(image)
    draw.rounded_rectangle((180,230,830,410),40,fill='#45687c');draw.polygon([(330,130),(650,130),(740,230),(260,230)],fill='#668b9f');draw.ellipse((260,355,365,460),fill='#26313a');draw.ellipse((650,355,755,460),fill='#26313a');draw.line((780,290,815,315),fill='#e85d4a',width=7)
    stream=io.BytesIO();image.save(stream,format='PNG');png=stream.getvalue()
    check('Missing CSRF rejected',reception.post(base+'/checkin',data=data).status_code==403)
    post(reception,'/checkin',{**data,'bookingId':pending},expected=400)
    check('Unconfirmed appointment cannot check in',scalar(f'SELECT COUNT(*) FROM job_cards WHERE booking_id={pending}')==0)
    post(reception,'/checkin',data,files={'photos':('fake.png',b'<script>bad</script>','image/png')},expected=400)
    check('Forged photo rolled back',scalar(f'SELECT COUNT(*) FROM job_cards WHERE booking_id={bid}')==0)
    post(reception,'/checkin',data,files={'photos':('large.png',b'x'*(5242881),'image/png')},expected=400)
    check('Oversized photo rejected atomically',scalar(f'SELECT COUNT(*) FROM job_cards WHERE booking_id={bid}')==0)
    snapshot(reception,f'/checkin?bookingId={bid}','01-Tiep-nhan-lich-xac-nhan.png')
    with page.expect_navigation(): page.get_by_role('button',name='Xác nhận tiếp nhận và tạo thẻ').click()
    check('Browser check-in submits the real multipart form','/jobs?jobId=' in page.url)
    job=scalar(f'SELECT job_id FROM job_cards WHERE booking_id={bid}')
    check('Check-in creates one inspection and service snapshot',scalar(f'SELECT COUNT(*) FROM vehicle_inspections WHERE job_id={job}')==1 and scalar(f'SELECT COUNT(*) FROM job_card_services WHERE job_id={job}')==2)
    post(reception,'/checkin',data,expected=400)
    check('Duplicate check-in blocked',scalar(f'SELECT COUNT(*) FROM job_cards WHERE booking_id={bid}')==1)
    check('Lookup by booking code and plate',marker in reception.get(base+'/checkin',params={'q':marker}).text)
    photo=scalar(f'SELECT photo_id FROM inspection_photos p JOIN vehicle_inspections i ON i.inspection_id=p.inspection_id WHERE i.job_id={job}')
    photo_names=sql(f'SELECT photo_url FROM inspection_photos p JOIN vehicle_inspections i ON i.inspection_id=p.inspection_id WHERE i.job_id={job}').splitlines()
    photo_response=reception.get(base+f'/inspections?action=photo&photoId={photo}'); check('Authenticated photo is displayed',photo_response.status_code==200 and photo_response.headers.get('Content-Type','').startswith('image/png') and photo_response.content.startswith(b'\x89PNG'))
    check('Photo not publicly accessible',requests.get(base+f'/inspections?action=photo&photoId={photo}',allow_redirects=False).status_code==302)
    post(tech,'/jobs',{'jobId':job,'action':'start'},expected=400)
    check('Unassigned technician cannot start',sql(f'SELECT status FROM job_cards WHERE job_id={job}')=='CREATED')
    bay=scalar('SELECT bay_id FROM service_bays ORDER BY bay_id LIMIT 1')
    aid=insert(f"INSERT INTO assignments(booking_id,bay_id,technician_id,start_time,estimated_end_time,status) VALUES ({bid},{bay},{sid},NOW(),DATE_ADD(NOW(),INTERVAL 2 HOUR),'ASSIGNED')")
    snapshot(tech,f'/jobs?jobId={job}','02-The-cong-viec-nhan-phan-cong.png')
    post(outsider,'/jobs',{'jobId':job,'action':'start'},expected=400)
    check('Other technician cannot start assigned job',sql(f'SELECT status FROM job_cards WHERE job_id={job}')=='CREATED')
    check('Other technician cannot view job or photo',outsider.get(base+f'/jobs?jobId={job}').status_code==400 and outsider.get(base+f'/inspections?action=photo&photoId={photo}').status_code==400)
    with page.expect_navigation(): page.get_by_role('button',name='Bắt đầu công việc').click()
    check('Assigned technician starts checked-in vehicle',sql(f'SELECT status FROM bookings WHERE booking_id={bid}')=='IN_PROGRESS')
    ids=[int(x) for x in sql(f'SELECT job_service_id FROM job_card_services WHERE job_id={job} ORDER BY job_service_id').splitlines()]
    post(outsider,'/jobs',{'jobId':job,'action':'completeItem','itemId':ids[0],'result':'Unauthorized'},expected=400)
    check('Other technician cannot change item',sql(f'SELECT status FROM job_card_services WHERE job_service_id={ids[0]}')=='PENDING')
    post(tech,'/jobs',{'jobId':job,'action':'submitQC'},expected=400)
    check('Incomplete items block QC',sql(f'SELECT status FROM job_cards WHERE job_id={job}')=='IN_SERVICE')
    for item in ids: post(tech,'/jobs',{'jobId':job,'action':'completeItem','itemId':item,'result':'Đã hoàn thành, vệ sinh và kiểm tra đúng quy trình.'})
    services=[int(x) for x in sql("SELECT service_id FROM services WHERE status='ACTIVE' ORDER BY service_id LIMIT 2").splitlines()]
    post(tech,'/additional-services',{'jobId':job,'action':'propose','serviceId':services[0],'cost':'250000.00','reason':'Cần xử lý vết bẩn bám sâu tại khu vực cản trước.'})
    rid=scalar(f'SELECT request_id FROM additional_service_requests WHERE job_id={job}')
    check('Pending additional service has no executable line',scalar(f'SELECT COUNT(*) FROM job_card_services WHERE additional_request_id={rid}')==0)
    post(tech,'/jobs',{'jobId':job,'action':'submitQC'},expected=400)
    check('Pending approval blocks QC submission',sql(f'SELECT status FROM job_cards WHERE job_id={job}')=='IN_SERVICE')
    snapshot(tech,f'/jobs?jobId={job}','03-Tien-do-va-phat-sinh-cho-duyet.png')
    denied=post(stranger,'/additional-services',{'requestId':rid,'action':'approve'},expected=400)
    assert re.search(r'<meta name="csrf-token" content="[^"]+"',denied.text), 'Error page must retain a usable session token'
    check('Another customer cannot approve',sql(f'SELECT customer_approved FROM additional_service_requests WHERE request_id={rid}')=='PENDING')
    post(reception,'/additional-services',{'requestId':rid,'action':'approve'},expected=400)
    check('Reception cannot approve for customer',sql(f'SELECT customer_approved FROM additional_service_requests WHERE request_id={rid}')=='PENDING')
    snapshot(customer,'/additional-services','04-Khach-hang-duyet-chi-phi.png')
    with page.expect_navigation(): page.locator(f'form:has(input[name="requestId"][value="{rid}"])').get_by_role('button',name='Đồng ý chi phí').click()
    extra=scalar(f'SELECT job_service_id FROM job_card_services WHERE additional_request_id={rid}')
    check('Approval snapshots agreed final price',sql(f'SELECT final_price FROM job_card_services WHERE job_service_id={extra}')=='250000.00')
    post(customer,'/additional-services',{'requestId':rid,'action':'reject'},expected=400)
    check('Approval cannot be changed or duplicated',scalar(f'SELECT COUNT(*) FROM job_card_services WHERE additional_request_id={rid}')==1)
    post(tech,'/additional-services',{'jobId':job,'action':'propose','serviceId':services[1],'cost':'100000','reason':'Dịch vụ tùy chọn, khách hàng có thể từ chối.'})
    rejected=scalar(f'SELECT MAX(request_id) FROM additional_service_requests WHERE job_id={job}')
    post(customer,'/additional-services',{'requestId':rejected,'action':'reject'})
    check('Rejected additional service cannot execute or bill',scalar(f'SELECT COUNT(*) FROM job_card_services WHERE additional_request_id={rejected}')==0)
    post(tech,'/jobs',{'jobId':job,'action':'completeItem','itemId':extra,'result':'Đã xử lý theo chi phí được khách hàng phê duyệt.'})
    ids.append(extra)
    post(tech,'/jobs',{'jobId':job,'action':'submitQC'})
    post(tech,'/quality-checks',{'jobId':job,'action':'review','checkerId':sid,'reviewed':[str(ids[0])],'passed':[str(ids[0])],'notes':'Thiếu hạng mục'},expected=400)
    check('QC requires every item to be inspected',sql(f'SELECT status FROM job_cards WHERE job_id={job}')=='QC_PENDING')
    post(outsider,'/quality-checks',{'jobId':job,'action':'review','checkerId':xsid,'reviewed':ids,'passed':ids,'notes':'Unauthorized'},expected=400)
    check('Unassigned technician cannot perform QC',scalar(f'SELECT COUNT(*) FROM quality_checks WHERE job_id={job}')==0)
    post(tech,'/quality-checks',{'jobId':job,'action':'review','checkerId':sid,'reviewed':ids,'passed':ids[1:],'notes':'Còn vết bẩn ở cản trước, cần vệ sinh lại hạng mục đầu tiên.'})
    check('Failed QC returns job and failed item to rework',sql(f'SELECT status FROM job_cards WHERE job_id={job}')=='IN_SERVICE' and sql(f'SELECT status FROM job_card_services WHERE job_service_id={ids[0]}')=='PENDING')
    check('Passed items keep completed results',all(sql(f'SELECT status FROM job_card_services WHERE job_service_id={i}')=='COMPLETED' for i in ids[1:]))
    snapshot(tech,f'/jobs?jobId={job}','05-QC-khong-dat-tra-lam-lai.png')
    post(tech,'/jobs',{'jobId':job,'action':'completeItem','itemId':ids[0],'result':'Đã vệ sinh lại cản trước, xử lý hết vết bẩn theo yêu cầu QC.'})
    post(tech,'/jobs',{'jobId':job,'action':'submitQC'})
    post(tech,'/quality-checks',{'jobId':job,'action':'review','checkerId':sid,'reviewed':ids,'passed':ids,'notes':'Tất cả hạng mục đạt, đủ điều kiện bàn giao thanh toán.'})
    check('Passed QC releases completed priced items for billing',sql(f'SELECT status FROM job_cards WHERE job_id={job}')=='QC_PASSED' and scalar(f"SELECT COUNT(*) FROM job_card_services WHERE job_id={job} AND status<>'COMPLETED'")==0)
    check('QC history retains rework and acceptance',scalar(f'SELECT COUNT(*) FROM quality_checks WHERE job_id={job}')==2)
    snapshot(tech,f'/jobs?jobId={job}','06-QC-dat-ban-giao-thanh-toan.png')
    snapshot(tech,f'/jobs?jobId={job}','07-The-cong-viec-dien-thoai.png',True)
    snapshot(customer,'/additional-services','08-Lich-su-duyet-va-tu-choi.png')
    snapshot(reception,'/jobs','09-Danh-sach-cong-viec.png')
    post(tech,'/jobs',{'jobId':job,'action':'completeItem','itemId':ids[0],'result':'Late edit'},expected=400)
    check('Accepted job rejects further work edits',sql(f'SELECT status FROM job_cards WHERE job_id={job}')=='QC_PASSED')
    # Competing check-in requests use the same booking lock and database unique key.
    race=new_booking(cid,vid)
    race_data={**data,'bookingId':race,'csrfToken':token(reception)}
    def receive_once(_):
        return requests.post(base+'/checkin',data=race_data,cookies=reception.cookies,allow_redirects=False,timeout=45).status_code
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool: statuses=list(pool.map(receive_once,range(2)))
    check('Concurrent check-in creates exactly one job',sorted(statuses)==[302,400] and scalar(f'SELECT COUNT(*) FROM job_cards WHERE booking_id={race}')==1,str(statuses))
    print('All acceptance checks passed.',flush=True)
except BaseException as exc:
    records.append({'test':'Acceptance run completed','result':'FAIL','detail':str(exc)})
    raise
finally:
    if browser:browser.close()
    if pw:pw.stop()
    # Only remove records linked to IDs created above, child-first; never touch existing appointments.
    if bookings:
        bids=','.join(map(str,bookings));jids=sql(f'SELECT job_id FROM job_cards WHERE booking_id IN ({bids})').splitlines()
        if jids:
            ji=','.join(jids)
            photo_names+=sql(f'SELECT p.photo_url FROM inspection_photos p JOIN vehicle_inspections i ON i.inspection_id=p.inspection_id WHERE i.job_id IN ({ji})').splitlines()
            sql(f'DELETE FROM quality_checks WHERE job_id IN ({ji}); DELETE FROM job_card_services WHERE job_id IN ({ji}); DELETE FROM additional_service_requests WHERE job_id IN ({ji}); DELETE p FROM inspection_photos p JOIN vehicle_inspections i ON i.inspection_id=p.inspection_id WHERE i.job_id IN ({ji}); DELETE FROM vehicle_inspections WHERE job_id IN ({ji}); DELETE FROM job_cards WHERE job_id IN ({ji});')
        sql(f'DELETE FROM assignments WHERE booking_id IN ({bids}); DELETE FROM booking_history WHERE booking_id IN ({bids}); DELETE FROM booking_services WHERE booking_id IN ({bids}); DELETE FROM bookings WHERE booking_id IN ({bids});')
    if vehicles:sql('DELETE FROM vehicles WHERE vehicle_id IN ('+','.join(map(str,vehicles))+')')
    if staff:sql('DELETE FROM staff WHERE staff_id IN ('+','.join(map(str,staff))+')')
    if customers:sql('DELETE FROM customers WHERE customer_id IN ('+','.join(map(str,customers))+')')
    if users:
        ui=','.join(map(str,users));sql(f'DELETE FROM user_roles WHERE user_id IN ({ui}); DELETE FROM users WHERE user_id IN ({ui});')
    root=Path('tmp/apache-tomcat-10.1.34/carcare-inspections').resolve()
    for name in set(photo_names):
        if re.fullmatch(r'[a-f0-9-]{36}\.(png|jpg)',name): (root/name).unlink(missing_ok=True)
    (args.output/'acceptance-results.json').write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding='utf-8')
    print(f'{len(records)} checks, {sum(r["result"]=="FAIL" for r in records)} failures. Evidence: {args.output}',flush=True)