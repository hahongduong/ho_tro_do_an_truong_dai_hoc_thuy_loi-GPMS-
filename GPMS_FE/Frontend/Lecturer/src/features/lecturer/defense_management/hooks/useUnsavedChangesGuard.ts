import { useContext, useEffect, useState } from 'react'
import { UNSAFE_NavigationContext } from 'react-router-dom'

type Navigate = (...args: unknown[]) => void

interface PatchableNavigator {
  push: Navigate
  replace: Navigate
}

const pathOf = (to: unknown): string =>
  typeof to === 'string' ? to : ((to as { pathname?: string })?.pathname ?? '')

/**
 * Chặn mất dữ liệu chưa lưu: hỏi lại trước khi đổi sinh viên / chế độ xem (qua confirmLeave), trước mọi điều
 * hướng trong ứng dụng (menu, tab, đổi Hội đồng) và khi tải lại / đóng trang.
 * App dùng BrowserRouter nên không có useBlocker: bọc push / replace của navigator trong lúc còn dữ liệu chưa lưu.
 * Giới hạn: nút Back / Forward của trình duyệt không bị chặn.
 */
export function useUnsavedChangesGuard(isDirty: boolean, onDiscard: () => void) {
  const { navigator } = useContext(UNSAFE_NavigationContext)
  const [pendingAction, setPendingAction] = useState<{ run: () => void } | null>(null)

  useEffect(() => {
    if (!isDirty) return undefined
    const target = navigator as unknown as PatchableNavigator
    const originalPush = target.push
    const originalReplace = target.replace

    const guard =
      (original: Navigate): Navigate =>
      (...args) => {
        // Hết phiên đăng nhập / đăng xuất thì không chặn
        if (pathOf(args[0]).startsWith('/login')) {
          original.apply(target, args)
          return
        }
        setPendingAction({ run: () => original.apply(target, args) })
      }
    target.push = guard(originalPush)
    target.replace = guard(originalReplace)

    const warnBeforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault()
      event.returnValue = ''
    }
    window.addEventListener('beforeunload', warnBeforeUnload)

    return () => {
      target.push = originalPush
      target.replace = originalReplace
      window.removeEventListener('beforeunload', warnBeforeUnload)
    }
  }, [isDirty, navigator])

  return {
    isAsking: pendingAction !== null,
    /** Chạy action ngay nếu không có gì chưa lưu, ngược lại hỏi trước */
    confirmLeave: (action: () => void) => {
      if (isDirty) setPendingAction({ run: action })
      else action()
    },
    stay: () => setPendingAction(null),
    discard: () => {
      const action = pendingAction
      setPendingAction(null)
      onDiscard()
      action?.run()
    },
  }
}
