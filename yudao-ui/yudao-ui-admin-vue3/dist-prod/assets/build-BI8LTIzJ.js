import"./rolldown-runtime-C8l0IUBa.js";import{Ei as T,Fi as O,Li as f,Mi as g,Na as n,Pi as L,Qi as z,Ri as t,X as V,aa as A,it as U,ma as K,n as P,oa as Q,pa as o,ta as C,uo as W,wa as i,ya as $,zi as G}from"./form-create-VUZ-5qgi.js";import{c as X}from"./is-C-9sYLGM.js";import{Nt as q,i as H,nt as Y,wt as Z}from"./index-B9xQjOS9.js";import{t as ee}from"./Dialog-CawEmQMY.js";import{t as ae}from"./ContentWrap-ryb64Gsi.js";import{n as v,t as ne}from"./java-CpHdZe_6.js";function te(r){const s=["true","false","null"],c={scope:"literal",beginKeywords:s.join(" ")};return{name:"JSON",aliases:["jsonc"],keywords:{literal:s},contains:[{className:"attr",begin:/"(\\.|[^\\"\r\n])*"(?=\s*:)/,relevance:1.01},{match:/[{}[\],:]/,className:"punctuation",relevance:0},r.QUOTE_STRING_MODE,c,r.C_NUMBER_MODE,r.C_LINE_COMMENT_MODE,r.C_BLOCK_COMMENT_MODE],illegal:"\\S"}}var oe={class:"h-[calc(100vh-var(--top-tool-height)-var(--tags-view-height)-var(--app-content-padding)-var(--app-content-padding)-2px)]"},se={key:0,ref:"editor"},le={class:"hljs"},ie=G({name:"InfraBuild",__name:"index",setup(r){const{t:s}=q(),c=Z(),w=i({switchType:[],autoActive:!0,useTemplate:!1,formOptions:{form:{labelWidth:"100px"}},fieldReadonly:!1,hiddenDragMenu:!1,hiddenDragBtn:!1,hiddenMenu:[],hiddenItem:[],hiddenItemConfig:{},disabledItemConfig:{},showSaveBtn:!1,showConfig:!0,showBaseForm:!0,showControl:!0,showPropsForm:!0,showEventForm:!0,showValidateForm:!0,showFormConfig:!0,showInputData:!0,showDevice:!0,appendConfigData:[]}),l=i(),u=i(!1),y=i(""),m=i(-1),p=i("");Y(l);const h=a=>{u.value=!0,y.value=a},N=()=>{h("\u751F\u6210 JSON"),m.value=0,p.value=l.value.getRule()},S=()=>{h("\u751F\u6210 Options"),m.value=1,p.value=l.value.getOption()},E=()=>{h("\u751F\u6210\u7EC4\u4EF6"),m.value=2,p.value=M()},M=()=>{const a=l.value.getRule(),e=l.value.getOption();return`<template>
    <form-create
      v-model:api="fApi"
      :rule="rule"
      :option="option"
      @submit="onSubmit"
    ></form-create>
  </template>
  <script setup lang=ts>
    const faps = ref(null)
    const rule = ref('')
    const option = ref('')
    const init = () => {
      rule.value = formCreate.parseJson('${P.toJson(a).replaceAll("\\","\\\\")}')
      option.value = formCreate.parseJson('${JSON.stringify(e)}')
    }
    const onSubmit = (formData) => {
      //todo \u63D0\u4EA4\u8868\u5355
    }
    init()
  <\/script>`},b=a=>{let e="json";return m.value===2&&(e="xml"),X(a)||(a=JSON.stringify(a,null,2)),v.highlight(a,{language:e,ignoreIllegals:!0}).value||"&nbsp;"};return z(async()=>{v.registerLanguage("xml",ne),v.registerLanguage("json",te)}),(a,e)=>{const d=V,D=A("fc-designer"),J=ae,x=U,I=ee,k=Q("dompurify-html");return C(),O(T,null,[t(J,{"body-style":{padding:"0px"},class:"!mb-0"},{default:o(()=>[g("div",oe,[t(D,{class:"my-designer",ref_key:"designer",ref:l,config:n(w)},{handle:o(()=>[t(d,{size:"small",type:"primary",plain:"",onClick:N},{default:o(()=>[...e[2]||(e[2]=[f("\u751F\u6210JSON",-1)])]),_:1}),t(d,{size:"small",type:"success",plain:"",onClick:S},{default:o(()=>[...e[3]||(e[3]=[f("\u751F\u6210Options",-1)])]),_:1}),t(d,{size:"small",type:"danger",plain:"",onClick:E},{default:o(()=>[...e[4]||(e[4]=[f("\u751F\u6210\u7EC4\u4EF6",-1)])]),_:1})]),_:1},8,["config"])])]),_:1}),t(I,{modelValue:n(u),"onUpdate:modelValue":e[1]||(e[1]=_=>$(u)?u.value=_:null),title:n(y),"max-height":"600"},{default:o(()=>[n(u)?(C(),O("div",se,[t(d,{style:{float:"right"},onClick:e[0]||(e[0]=_=>(async B=>{const{copy:j,copied:F,isSupported:R}=H({legacy:!0,source:JSON.stringify(B,null,2)});R?(await j(),n(F)&&c.success(s("common.copySuccess"))):c.error(s("common.copyError"))})(n(p)))},{default:o(()=>[f(W(n(s)("common.copy")),1)]),_:1}),t(x,{height:"580"},{default:o(()=>[g("div",null,[g("pre",null,[K(g("code",le,null,512),[[k,b(n(p))]])])])]),_:1})],512)):L("",!0)]),_:1},8,["modelValue","title"])],64)}}});export{ie as default};
