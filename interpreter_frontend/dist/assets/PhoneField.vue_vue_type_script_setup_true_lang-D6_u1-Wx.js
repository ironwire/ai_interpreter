import{c as n,d as y,a as s,b as e,e as i,t as a,f as u,C as h,o as l,n as _,u as x,F as v,r as k,i as w}from"./index-CEjHcmyw.js";import{_ as $}from"./BrandMark.vue_vue_type_script_setup_true_lang-B5NSMSBM.js";import{_ as C}from"./ThemeToggle.vue_vue_type_script_setup_true_lang-Dcx-ChqY.js";/**
 * @license lucide-vue-next v0.564.0 - ISC
 *
 * This source code is licensed under the ISC license.
 * See the LICENSE file in the root directory of this source tree.
 */const V=n("chevron-down",[["path",{d:"m6 9 6 6 6-6",key:"qrunsl"}]]);/**
 * @license lucide-vue-next v0.564.0 - ISC
 *
 * This source code is licensed under the ISC license.
 * See the LICENSE file in the root directory of this source tree.
 */const R=n("eye-off",[["path",{d:"M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49",key:"ct8e1f"}],["path",{d:"M14.084 14.158a3 3 0 0 1-4.242-4.242",key:"151rxh"}],["path",{d:"M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143",key:"13bj9a"}],["path",{d:"m2 2 20 20",key:"1ooewy"}]]);/**
 * @license lucide-vue-next v0.564.0 - ISC
 *
 * This source code is licensed under the ISC license.
 * See the LICENSE file in the root directory of this source tree.
 */const T=n("eye",[["path",{d:"M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0",key:"1nclc0"}],["circle",{cx:"12",cy:"12",r:"3",key:"1v7zrd"}]]);/**
 * @license lucide-vue-next v0.564.0 - ISC
 *
 * This source code is licensed under the ISC license.
 * See the LICENSE file in the root directory of this source tree.
 */const U=n("lock",[["rect",{width:"18",height:"11",x:"3",y:"11",rx:"2",ry:"2",key:"1w4ew1"}],["path",{d:"M7 11V7a5 5 0 0 1 10 0v4",key:"fwvmzm"}]]);/**
 * @license lucide-vue-next v0.564.0 - ISC
 *
 * This source code is licensed under the ISC license.
 * See the LICENSE file in the root directory of this source tree.
 */const z=n("phone",[["path",{d:"M13.832 16.568a1 1 0 0 0 1.213-.303l.355-.465A2 2 0 0 1 17 15h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2A18 18 0 0 1 2 4a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-.8 1.6l-.468.351a1 1 0 0 0-.292 1.233 14 14 0 0 0 6.392 6.384",key:"9njp5v"}]]),M={class:"flex min-h-screen flex-col bg-background bg-gradient-app"},L={class:"flex items-center justify-between px-4 py-4 sm:px-6"},j={class:"flex flex-1 items-center justify-center px-4 py-8"},E={class:"w-full max-w-md"},A={class:"mb-6 text-center"},B={class:"text-2xl font-bold tracking-tight"},F={key:0,class:"mt-1.5 text-sm text-muted-foreground"},N={class:"glass rounded-2xl p-6 shadow-xl sm:p-8"},D={class:"mt-6"},W=y({__name:"AuthLayout",props:{title:{},subtitle:{}},setup(t){return(r,m)=>(l(),s("div",M,[e("header",L,[i($,{size:"sm"}),i(C)]),e("main",j,[e("div",E,[e("div",A,[e("h1",B,a(t.title),1),t.subtitle?(l(),s("p",F,a(t.subtitle),1)):u("",!0)]),e("div",N,[h(r.$slots,"default")]),e("div",D,[h(r.$slots,"footer")])])])]))}}),I={class:"relative"},P={key:0,class:"glass absolute left-0 top-full z-20 mt-1 w-44 overflow-hidden rounded-xl py-1 shadow-xl"},S=["onClick"],q={class:"flex flex-1 items-center gap-2 px-3"},O=["value"],G={key:0,class:"mt-1.5 text-xs text-danger"},X=y({__name:"PhoneField",props:{modelValue:{},code:{},error:{}},emits:["update:modelValue","update:code"],setup(t,{emit:r}){const m=t,f=r,b=[{code:"+86",label:"中国 +86",flag:"🇨🇳"},{code:"+852",label:"中国香港 +852",flag:"🇭🇰"},{code:"+886",label:"中国台湾 +886",flag:"🇹🇼"},{code:"+1",label:"美国 +1",flag:"🇺🇸"},{code:"+44",label:"英国 +44",flag:"🇬🇧"},{code:"+81",label:"日本 +81",flag:"🇯🇵"}],d=w(!1);function g(p){f("update:code",p),d.value=!1}return(p,c)=>(l(),s("div",null,[e("div",{class:_(["flex items-stretch overflow-hidden rounded-xl border bg-input transition-colors focus-within:border-primary",t.error?"border-danger":"border-border"])},[e("div",I,[e("button",{type:"button",class:"flex h-full items-center gap-1.5 border-r border-border px-3 text-sm font-medium text-foreground",onClick:c[0]||(c[0]=o=>d.value=!d.value)},[e("span",null,a(m.code),1),i(x(V),{size:14,class:"text-muted-foreground"})]),d.value?(l(),s("ul",P,[(l(),s(v,null,k(b,o=>e("li",{key:o.code},[e("button",{type:"button",class:"flex w-full items-center gap-2 px-3 py-2 text-left text-sm text-foreground transition-colors hover:bg-primary/15",onClick:H=>g(o.code)},[e("span",null,a(o.flag),1),e("span",null,a(o.label),1)],8,S)])),64))])):u("",!0)]),e("div",q,[i(x(z),{size:16,class:"text-muted-foreground"}),e("input",{value:t.modelValue,type:"tel",inputmode:"numeric",placeholder:"请输入手机号",class:"w-full bg-transparent py-3 text-sm text-foreground outline-none placeholder:text-muted-foreground",onInput:c[1]||(c[1]=o=>f("update:modelValue",o.target.value))},null,40,O)])],2),t.error?(l(),s("p",G,a(t.error),1)):u("",!0)]))}});export{R as E,U as L,W as _,X as a,T as b};
