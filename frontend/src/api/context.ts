import { createContext, useContext } from 'react'
import { defaultApi } from './index'
import type { JobsApi } from './types'

export const ApiContext = createContext<JobsApi>(defaultApi)

export const useApi = () => useContext(ApiContext)
