import { ref } from "vue"

export type Theme = "dark" | "light"

const STORAGE_KEY = "ll_theme"
const theme = ref<Theme>("dark")

function apply(next: Theme) {
  const root = document.documentElement
  if (next === "light") {
    root.classList.add("light")
    root.classList.remove("dark")
  } else {
    root.classList.add("dark")
    root.classList.remove("light")
  }
}

export function initTheme() {
  const saved = (localStorage.getItem(STORAGE_KEY) as Theme | null) ?? "dark"
  theme.value = saved
  apply(saved)
}

export function useTheme() {
  function setTheme(next: Theme) {
    theme.value = next
    localStorage.setItem(STORAGE_KEY, next)
    apply(next)
  }
  function toggleTheme() {
    setTheme(theme.value === "dark" ? "light" : "dark")
  }
  return { theme, setTheme, toggleTheme }
}
