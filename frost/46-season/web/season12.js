/* Local planner. All player state lives in memory; no requests to a game server. */
const Season12=(()=>{
  const D=window.seasonSource, volumes=catalog.specializations21.volumes
  const byIndex=new Map(all.filter(x=>!x.book).map(x=>[x.nativeIndex,x]))
  if(byIndex.size!==237)throw Error('Season catalog mismatch')
  const rows=Object.entries(D.nodes).map(([k,[group,school,gate,cost,req,extra]])=>({id:+k,x:byIndex.get(+k),group,school,gate,cost,req,extra}))
  for(const row of rows){
    if(!row.x||JSON.stringify(row.x.cost)!==JSON.stringify(row.cost))throw Error('Price mismatch at '+row.id)
  }
  const main=[0,1,2,3,11,4,6,7], schools=['Мороз','Руны','Духи','Пламя','Тьма','Лечение']
  const choices=[...main,...schools.map((_,i)=>300+i),...volumes.map(v=>v.nativeIndex)]
  const title=n=>n===999?'Все навыки':n>=300?schools[n-300]:n>=140?volumes.find(v=>v.nativeIndex===n).name:branches[branchIds.indexOf(n)]
  const branch=n=>n===999?'Великий свиток':n>=300?'Школа магии':n>=140?'Специализация':'Ветка'
  const specIds=()=>volumes.filter(v=>rank(v.nodes[0])>0)
  const legendary=()=>specIds().filter(v=>v.kind==='legendary').length
  function block(v){
    if(rank(v.nodes[0]))return ''
    if(v.kind==='legendary'&&legendary())return 'Легендарная специализация уже выбрана'
    if(specIds().length>=2)return 'Уже изучены две специализации'
    return ''
  }
  const baseline=()=>D.items.map((items,i)=>items.map(()=>i===0))
  const tally=(c,i)=>c[i].reduce((n,on,j)=>n+(on?D.items[i][j][1]:0),0)
  const earned=c=>c.reduce((s,_,i)=>s+tally(c,i),0)
  const value=(r,l)=>r.cost.slice(0,l).reduce((a,b)=>a+b,0)
  const matches=(r,n)=>n===999||r.group===n||r.group===3&&r.school+300===n
  const investment=(n=999)=>rows.reduce((s,r)=>s+(matches(r,n)?value(r,rank(r.x)):0),0)
  const image=(src,w)=>`<img width="${w}" height="${w}" src="${src}" alt="" draggable="false">`
  const icon=i=>i===10?'season-lucky.png':(byIndex.get(D.art[i])?.icon||volumes.find(v=>v.nativeIndex===D.art[i])?.icon||'assets/point-shard.svg')
  let waypoint=-1, checked=baseline(),selected=0,mode='income',target=0,confirm=false,lock=0,offset=0,panel,previousFocus
  const now=()=>Date.now()+offset
  const sum=()=>{pts=earned(checked)-investment()}
  const button=(act,what,cls='',attrs='')=>`<button type="button" class="${cls}" data-season-action="${act}" ${attrs}>${what}</button>`
  const divider='<div class="s12Rule"><i></i></div>'
  const gold=image('assets/point-shard.svg',25)
  function message(t){
    const toast=panel.querySelector('#seasonToast')
    if(!toast)return
    toast.textContent=t;toast.hidden=false
    clearTimeout(message.t);message.t=setTimeout(()=>toast.hidden=true,3200)
  }
  function change(c){
    if(earned(c)<investment()){
      message('Сначала верните вложенные очки через свиток забвения.');return
    }
    waypoint=-1;checked=c;sum();render()
  }
  function toggle(i,j){
    if(!i)return
    const c=checked.map(row=>row.slice()),v=!c[i][j]
    c[i][j]=v
    if(i===6&&v)c[5][j]=true
    if(i===5&&!v)c[6][j]=false
    if(i===7||i===10||(i===8&&j<3)){
      const n=i===8?3:c[i].length
      for(let k=0;k<n;k++)if(v?k<=j:k>=j)c[i][k]=v
    }
    change(c)
  }
  function simulate(id){
    if(id==='start')return change(baseline())
    const marks=id==='active'?[1,6,6,6,7,4,2,6,4,5,2,1]:D.items.map(x=>x.length)
    const c=D.items.map((q,i)=>q.map((_,j)=>j<marks[i]))
    change(c)
  }
  function plan(n){
    const before={},after={}
    for(const r of rows){
      before[r.id]=rank(r.x);after[r.id]=matches(r,n)?0:before[r.id]
    }
    const ok=group=>group.every(([k,l])=>after[k]>=l)
    for(let any=true;any;){
      any=false
      const core=rows.reduce((s,r)=>s+(r.gate?0:value(r,after[r.id])),0)
      for(const r of rows){
        let t=after[r.id];if(!t)continue
        if(r.gate&&(core<r.gate||after[r.group]<1))t=0
        if(t&&r.req.length&&!r.req.some(ok))t=0
        if(t>1&&!ok(r.extra))t=1
        if(t!==after[r.id]){after[r.id]=t;any=true}
      }
    }
    const lost=rows.filter(r=>before[r.id]!==after[r.id])
    const stripped=slots.map(id=>id&&after[by(id)?.nativeIndex]===0?'':id)
    const cost=r=>value(r,before[r.id])-value(r,after[r.id])
    return {lost,after,before,stripped,cost,refund:lost.reduce((s,r)=>s+cost(r),0),
      deps:lost.filter(r=>!matches(r,n)).length,cleared:slots.filter((id,i)=>id&&!stripped[i]).length}
  }
  function apply(){
    if(!confirm||lock>now()||!investment(target))return
    const p=plan(target)
    for(const r of p.lost){
      if(p.after[r.id])ranks[r.x.ref]=p.after[r.id]
      else delete ranks[r.x.ref]
    }
    slots=p.stripped;previousBar=null;paths={};trail=[];confirm=false
    lock=now()+43200000;sum()
    mode='income';render();play('undo')
    message('Возвращено очков · '+p.refund+'   Книги сохранены')
  }
  function progress(){
    const total=earned(checked),left=D.total-total
    return `<div class="s12Heading"><strong>Заработано</strong><b>${gold} ${total} / ${D.total}</b></div>
      <div class="s13Progress" role="progressbar" aria-label="Заработано очков" aria-valuenow="${total}" aria-valuemin="0" aria-valuemax="${D.total}"><i style="width:${total*100/D.total}%"></i></div>
      <div class="s12Sub">Источники очков<small>${left?'Осталось получить · '+left:'Все очки получены'}</small></div>`
  }
  function report(){
    return `<div class="s12Totals"><div><span>Свободно</span><b>${pts}</b></div><div>${button('costs','<span>Вложено  ›</span><b>'+investment()+'</b>','s12CostButton')}</div>
      ${button('scroll',image('scroll-lesser.png',52)+'Свитки забвения','s12Main')}</div>`
  }
  function costs(){
    const row=n=>'<div class="s12Price"><span>'+title(n)+'</span><b>'+investment(n)+' / '+rows.filter(r=>matches(r,n)).reduce((s,r)=>s+value(r,r.cost.length),0)+'</b></div>'
    return '<div class="s12Paper costs"><h2>Стоимость веток</h2>'+divider+
      '<small>Вложено / Все ранги</small>'+main.map(row).join('')+divider+
      '<small>Из них в школах магии</small>'+schools.map((_,i)=>row(300+i)).join('')+
      '<div class="s12Proceed">'+button('item/0','‹  Мой прогресс','s12Main')+'</div></div>'
  }
  function income(){

    const cards=D.items.map((_,i)=>{
      const got=tally(checked,i),max=D.maximum[i],state=(got===max?'complete ':'')+(i===selected?'current':'')
      return button('item/'+i,`${image(icon(i),55)}<div><div>${D.names[i]}<strong>${got} / ${max}</strong></div><div class="s12Meter"><b style="width:${got*100/max}%"></b></div></div>`,state,'aria-pressed="'+(i===selected)+'"')
    }).join('')
    const board=`<div class="s12Map">${progress()}<div class="s12Grid">${cards}</div>${report()}</div>`
    if(selected===12)return board+costs()
    if(selected===4)return exploration(board)
    const right=selected?D.items[selected].map(([label,prize,hint],j)=>
      button('goal/'+j,`<i></i><span>${label}${hint?'<small>'+hint+'</small>':''}</span><b>+${prize}</b>`,checked[selected][j]?'done':'','aria-pressed="'+checked[selected][j]+'"')).join(''):
      `<div class="s12Info"><div>Стартовые очки <b>3</b></div><div>За выполненные цели <b>${earned(checked)-3}</b></div>
       <div>Свободно <b>${pts}</b></div><div>Вложено <b>${investment()}</b></div>
       <div class="s13InfoBreak">Специализации <b>${specIds().length} / 2</b></div>
       <div>Из них легендарных <b>${legendary()} / 1</b></div></div>
       <p>Нажмите «Вложено», чтобы сравнить стоимость веток.</p>
       ${button('books','К специализациям  ›','s12PaperButton')}`
    return board+`<div class="s12Paper"><h2>${D.names[selected]}</h2>${divider}<p>${D.guides[selected]}</p>
       <div class="s12Tasks" data-count="${D.items[selected].length}">${right}</div>${divider}
       <strong class="s12Got">Получено   ${tally(checked,selected)} / ${D.maximum[selected]}</strong></div>`
  }
  function exploration(board){
    const sites=D.items[4].map(([name,reward,hint],j)=>{
      const active=waypoint===j,done=checked[4][j]
      return button('course/'+j,`<i></i><span>${name}<small>${done?'Посещено':hint}</small></span><b>${active?'Снять':done?'+1':'Вести ›'}</b>`,
        (done?'done ':'')+(active?'traced':''),'aria-pressed="'+active+'"')
    }).join('')
    const right=`<div class="s12Paper survey"><h2>${D.names[4]}</h2>${divider}<p>${D.guides[4]}</p>
      <div class="s12Tasks" data-count="8">${sites}</div>
      <div class="s13Hint">${tally(checked,4)===8?'Вы посетили все восемь мест.':'В игре возьмите Полевой атлас и нажмите ПКМ. Для создания нужны книга и компас.'}</div>${divider}
      <strong class="s12Got">Посещено   ${tally(checked,4)} / ${D.maximum[4]}</strong></div>`
    if(waypoint<0)return board+right
    const [name,,heading]=D.items[4][waypoint],done=checked[4][waypoint]
    return `<div class="s12Map field">
      <div class="s12Heading"><strong>${name}</strong>${button('back','‹  К источникам','s12Text')}</div>
      <figure><img src="season-field-${waypoint}.png" width="1600" height="900" alt="Полевой атлас в игре. От спавна на ${heading}." draggable="false">
        <button type="button" class="s13OnMap close" aria-label="Закрыть карту" data-season-action="closeChart"></button>
        <button type="button" class="s13OnMap stop" aria-label="Остановить ведение" data-season-action="stopChart"></button></figure>
      <div class="s13Course"><div><strong>${heading}</strong><small>Полевой атлас · кадр из игры</small></div>
      ${button('goal/'+waypoint,done?'Снять отметку посещения':'Отметить посещение  +1','s12Main')}</div></div>`+right
  }
  function scroll(n){
    const big=n===999
    return button('scope/'+n,image(big?'scroll-greater.png':'scroll-lesser.png',77)+
        `<div><strong>${big?'Великий':'Малый'} свиток</strong><span>${big?'Все навыки':'Одна ветка, школа или книга'}</span><small>Ворон · ${big?24:8} монет</small></div>`,
        (target===999)===big?'current':'')
  }
  function reset(){
    const can=choices.filter(n=>investment(n)>0)
    const details=plan(target),ready=details.refund>0&&now()>=lock,tooSoon=now()<lock
    const list=can.map(n=>button('scope/'+n,`<span><small>${branch(n)}</small>${title(n)}</span><b>${investment(n)}</b>`,n===target?'current':'')).join('')
    const lost=details.lost.map(r=>`<div>${image(r.x.icon,41)}<span>${r.x.name}${!matches(r,target)?'<small>Зависимый навык</small>':''}</span><b>${details.before[r.id]} → ${details.after[r.id]}</b></div>`).join('')
    const bottom=tooSoon?button('skip','В примерке · пропустить 12 ч','s12Main'):ready?
      (confirm?`<div class="s12Decide">${button('cancel','Назад','s12PaperButton')}${button('apply','Подтвердить','s12Main')}</div>`:
        button('confirm','Использовать свиток','s12Main')):'Сначала изучите навык'
    return `<div class="s12Map reset">
      <div class="s12Heading"><strong>Свитки забвения</strong>${button('income','‹  Источники очков','s12Text')}</div>
      <div class="s12Scrolls">${scroll(-1)}${scroll(999)}</div>
      <div class="s12Sub">Вложения<small>Всего · ${investment()}</small></div>
      <div class="s12Scopes">${list||'<p>Изученные ветки появятся здесь.</p>'}</div>
      <div class="s12Note">Свитки продаёт Ворон-барахольщик. За первую победу над всеми четырьмя боссами вы получите один великий свиток. Книги останутся прочитанными.<br>Повторный сброс через 12 реальных часов. В бою свитки недоступны.</div>
      </div>
      <div class="s12Paper reset"><h2>${can.length||target===999 ? title(target) : 'Малый свиток'}</h2>${divider}
      <p>${confirm?'В игре спишется один '+(target===999?'великий':'малый')+' свиток. Вернуть эти навыки можно будет за очки.':tooSoon?'Следующий сброс будет доступен через 12 часов.':'Проверьте, какие навыки и назначения будут сняты.'}</p>
      <div class="s12Lost">${lost||'<p>Здесь пока нет вложений.</p>'}</div>
      <div class="s12Info"><div>Зависимых навыков<b>${details.deps}</b></div><div>Освободится ячеек<b>${details.cleared}</b></div></div>
      ${divider}<strong class="s12Got">К возврату  ${gold}  ${details.refund}</strong><div class="s12Proceed">${bottom}</div></div>`
  }
  function render(){
    const oldFocus=panel.contains(document.activeElement)?document.activeElement?.dataset.seasonAction:null
    const positions=['.s12Scopes','.s12Tasks'].map(s=>panel.querySelector(s)?.scrollTop||0)
    const i=panel.dataset.source
    panel.dataset.source=selected
    panel.innerHTML=`<div class="s12Bar"><span>✦</span> Атлас Северных земель <b>Сезонный путь</b>${button('close','‹  К навыкам','s12Text')}</div>
      <div class="s12Body">${mode==='income'?income():reset()}</div>
      <div class="s12Base"><strong>Примерка</strong><span>${mode==='income'?(selected===4?'Направления от спавна. В игре отсчёт идёт от вас.':'Отмечайте цели справа, чтобы примерить сборку.'):'Действия на этой странице не влияют на игру.'}</span>
      ${mode==='income'?button('start','С начала · 3')+button('active','Пример · 70')+button('max','Все цели · 80'):'<span>Книги сохраняются</span>'}</div>
      <div role="status" id="seasonToast" hidden></div>`
    if(oldFocus)panel.querySelector('[data-season-action="'+oldFocus+'"]')?.focus({preventScroll:true})
    if(String(i)===String(selected))['.s12Scopes','.s12Tasks'].forEach((q,k)=>{if(panel.querySelector(q))panel.querySelector(q).scrollTop=positions[k]})
  }
  function route(action){
    const [cmd,arg]=action.split('/'),n=+arg
    play('click',1.04,.65)
    switch(cmd){
      case 'course':
        if(selected===4&&D.items[4][n])waypoint=waypoint===n?-1:n
        break
      case 'stopChart':case 'closeChart':case 'back':waypoint=-1;break
      case 'start':case 'active':case 'max':return simulate(cmd)
      case 'goal':return toggle(selected,n)
      case 'item':waypoint=-1;selected=n;break
      case 'costs':waypoint=-1;selected=selected===12?0:12;break
      case 'books':close();Special21.overview(true);return
      case 'scroll':case 'scope':
        target=cmd==='scope'&&n>=0?n:choices.find(id=>investment(id)>0)??0
        mode='scroll';confirm=false;break
      case 'income':mode='income';confirm=false;break
      case 'skip':offset+=43200000;break
      case 'confirm':confirm=true;break
      case 'cancel':confirm=false;break
      case 'apply':return apply()
      case 'close':return close()
    }
    render()
  }
  function close(){
    if(panel.hidden)return
    waypoint=-1;panel.hidden=true
    for(const e of $('#stage').children)if(e!==panel)e.inert=false
    confirm=false;sum();draw()
    ;(previousFocus?.isConnected&&previousFocus!==document.body?previousFocus:$('#points')).focus({preventScroll:true})
  }
  function open(n){
    if(pendingBook||drag)return
    dlg.close();tip.style.display='none'
    previousFocus=document.activeElement
    panel.hidden=false
    for(const e of $('#stage').children)if(e!==panel)e.inert=true
    mode=n==null?'income':'scroll';target=n??0;confirm=false
    sum();render();panel.focus({preventScroll:true})
  }
  function init(){
    panel=document.createElement('div')
    panel.id='seasonPanel';panel.hidden=true;panel.tabIndex=-1
    panel.setAttribute('role','dialog');panel.setAttribute('aria-modal','true');panel.setAttribute('aria-label','Сезонный путь')
    $('#stage').append(panel)
    panel.addEventListener('click',e=>{
      const a=e.target.closest('[data-season-action]')
      if(a)route(a.dataset.seasonAction)
    })
    window.addEventListener('keydown',e=>{
      if(panel.hidden)return
      e.stopImmediatePropagation()
      if(e.key==='Escape'){
        e.preventDefault();route(confirm?'cancel':waypoint>=0?'back':mode==='income'?'close':'income')
      }
    },true)
    const args=new URLSearchParams(location.search)
    if(document.body.dataset.season==='field'){
      selected=4
      waypoint=1
    }
    if(document.body.dataset.season||args.has('season')||location.hash==='#season')open()
  }
  return {init,open,block,plan,investment}
})()
